package ru.otus.hw.repositories;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import ru.otus.hw.exceptions.EntityNotFoundException;
import ru.otus.hw.models.Author;
import ru.otus.hw.models.Book;
import ru.otus.hw.models.Genre;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JdbcBookRepository implements BookRepository {

    private final GenreRepository genreRepository;

    private final NamedParameterJdbcTemplate namedJdbcOperations;

    @Override
    public Optional<Book> findById(long id) {
        Book book = namedJdbcOperations.query(
                "select b.id, b.title, b.author_id, a.full_name from books as b " +
                        "join authors as a on b.author_id = a.id where b.id = :id",
                Map.of("id", id),
                new BookResultSetExtractor()
        );

        if (book == null) {
            return Optional.empty();
        }

        var genres = genreRepository.findAll();
        var relations = getAllGenreRelations();
        mergeBooksInfo(List.of(book), genres, relations);
        return Optional.of(book);
    }

    @Override
    public List<Book> findAll() {
        var genres = genreRepository.findAll();
        var books = getAllBooksWithoutGenres();
        var relations = getAllGenreRelations();
        mergeBooksInfo(books, genres, relations);
        return books;
    }

    @Override
    public Book save(Book book) {
        if (book.getId() == 0) {
            return insert(book);
        }
        return update(book);
    }

    @Override
    public void deleteById(long id) {
        namedJdbcOperations.update("delete from books where id = :id", Map.of("id", id));
        namedJdbcOperations.update("delete from books_genres where book_id = :id", Map.of("id", id));
    }

    private List<Book> getAllBooksWithoutGenres() {
        return namedJdbcOperations.query("select b.id, b.title, b.author_id, a.full_name from books as b " +
                "join authors as a on b.author_id = a.id",
                new BookRowMapper()
        );
    }

    private List<BookGenreRelation> getAllGenreRelations() {
        return namedJdbcOperations.query("select book_id, genre_id from books_genres",
                (rs, num) -> new BookGenreRelation(rs.getLong("book_id"),
                        rs.getLong("genre_id"))
        );
    }

    private void mergeBooksInfo(List<Book> booksWithoutGenres, List<Genre> genres,
                                List<BookGenreRelation> relations) {
        for (Book book: booksWithoutGenres) {
            long bId = book.getId();
            List<Long> genreIds = relations.stream().filter((relation) -> relation.bookId == bId)
                    .map(BookGenreRelation::genreId).toList();
            List<Genre> bGenres = genres.stream().filter((genre) -> genreIds.contains(genre.getId())).toList();
            book.setGenres(bGenres);
        }
    }

    private Book insert(Book book) {
        var keyHolder = new GeneratedKeyHolder();

        namedJdbcOperations.update(
                "insert into books(title, author_id) values (:title, :author_id)",
                new MapSqlParameterSource()
                        .addValue("title", book.getTitle())
                        .addValue("author_id", book.getAuthor().getId()),
                keyHolder
        );

        //noinspection DataFlowIssue
        book.setId(keyHolder.getKeyAs(Long.class));
        batchInsertGenresRelationsFor(book);
        return book;
    }

    private Book update(Book book) {
        int updated = namedJdbcOperations.update("update books set title = :title, author_id = :author_id " +
                        "where id = :id",
                new MapSqlParameterSource()
                        .addValue("title", book.getTitle())
                        .addValue("author_id", book.getAuthor().getId())
                        .addValue("id", book.getId()))
        ;

        if (updated == 0) {
            throw new EntityNotFoundException("Book with id " + book.getId() + " not found");
        }

        removeGenresRelationsFor(book);
        batchInsertGenresRelationsFor(book);

        return book;
    }

    private void batchInsertGenresRelationsFor(Book book) {
        SqlParameterSource[] batchArgs = book.getGenres().stream()
                .map(genre -> new MapSqlParameterSource()
                        .addValue("book_id", book.getId())
                        .addValue("genre_id", genre.getId()))
                .toArray(SqlParameterSource[]::new);

        namedJdbcOperations.batchUpdate(
                "insert into books_genres(book_id, genre_id) values (:book_id, :genre_id)",
                batchArgs
        );
    }

    private void removeGenresRelationsFor(Book book) {
        namedJdbcOperations.update(
                "delete from books_genres where book_id = :bookId",
                Map.of("bookId", book.getId())
        );
    }

    private static class BookRowMapper implements RowMapper<Book> {

        @Override
        public Book mapRow(ResultSet rs, int rowNum) throws SQLException {
            long id = rs.getLong("id");
            String title = rs.getString("title");
            long authorId = rs.getLong("author_id");
            String fullName = rs.getString("full_name");
            return new Book(id, title, new Author(authorId, fullName), new ArrayList<>());
        }
    }

    @SuppressWarnings("ClassCanBeRecord")
    @RequiredArgsConstructor
    private static class BookResultSetExtractor implements ResultSetExtractor<Book> {

        @Override
        public Book extractData(ResultSet rs) throws SQLException, DataAccessException {
            if (rs.next()) {
                return new Book(
                        rs.getLong("id"),
                        rs.getString("title"),
                        new Author(
                                rs.getLong("author_id"),
                                rs.getString("full_name")),
                        new ArrayList<>()
                );
            }
            return null;
        }
    }

    private record BookGenreRelation(long bookId, long genreId) {
    }
}
