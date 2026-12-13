package ru.otus.hw.dao;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import ru.otus.hw.config.AppProperties;
import ru.otus.hw.domain.Answer;
import ru.otus.hw.domain.Question;
import ru.otus.hw.exceptions.QuestionReadException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@SpringBootTest
public class CsvQuestionDaoTest {
    @MockitoBean
    private AppProperties appProperties;

    @Autowired
    private QuestionDao questionDao;

    @Test
    void shouldReadQuestionsFromCsv() {
        when(appProperties.getTestFileName()).thenReturn("questions.csv");

        List<Question> questions = questionDao.findAll();

        assertThat(questions).hasSize(3);
        Question first = questions.get(0);
        assertThat(first.text()).isEqualTo("Is there life on Mars?");
        assertThat(first.answers())
                .extracting(Answer::text)
                .containsExactly("Science doesn't know this yet", "Certainly. The red UFO is from Mars. And green is from Venus", "Absolutely not");
        assertThat(first.answers())
                .extracting(Answer::isCorrect)
                .containsExactly(true, false, false);
    }

    @Test
    void shouldThrowExceptionWhenFileNotFound() {
        when(appProperties.getTestFileName()).thenReturn("fileNotFound.csv");

        assertThatThrownBy(() -> questionDao.findAll())
                .isInstanceOf(QuestionReadException.class);
    }
}
