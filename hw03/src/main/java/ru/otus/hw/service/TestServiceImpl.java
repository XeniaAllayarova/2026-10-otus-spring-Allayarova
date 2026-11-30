package ru.otus.hw.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.otus.hw.dao.QuestionDao;
import ru.otus.hw.domain.Answer;
import ru.otus.hw.domain.Student;
import ru.otus.hw.domain.TestResult;

import java.util.List;

@RequiredArgsConstructor
@Service
public class TestServiceImpl implements TestService {

    private final IOService ioService;

    private final QuestionDao questionDao;

    // Из небольших улучшений: в TestServiceImpl.executeTestFor() верхняя граница допустимого ответа на единицу больше количества вариантов, из-за чего при выборе несуществующего ответа возникнет IndexOutOfBoundsException. Лучше передавать answerList.size() в readIntForRange().
    @Override
    public TestResult executeTestFor(Student student) {
        ioService.printLine("");
        ioService.printFormattedLine("Please answer the questions below%n");
        var questions = questionDao.findAll();
        var testResult = new TestResult(student);

        for (var question: questions) {
            ioService.printLine(question.text());

            int answerNum = 1;
            List<Answer> answerList = question.answers();
            for (Answer answer : answerList) {
                ioService.printLine(answerNum++ + ". " + answer.text());
            }

            int studentAnswer = ioService.readIntForRange(1, answerNum, "Invalid number");
            var isAnswerValid = answerList.get(studentAnswer - 1).isCorrect();
            testResult.applyAnswer(question, isAnswerValid);
        }
        return testResult;
    }
}
