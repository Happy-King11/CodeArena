package com.codearena.codearenabackendjudgeservice.judge;

import com.codearena.codearenabackendmodel.model.codesandbox.JudgeInfo;
import com.codearena.codearenabackendmodel.model.entity.Question;
import com.codearena.codearenabackendmodel.model.entity.QuestionSubmit;
import com.codearena.codearenabackendmodel.model.dto.question.JudgeCase;
import com.codearena.codearenabackendjudgeservice.judge.strategy.JudgeContext;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;

class JudgeManagerTest {
    private String verdict(String language, String output, long time, long memory) {
        Question question = new Question();
        question.setJudgeConfig("{\"timeLimit\":200,\"memoryLimit\":1024}");
        QuestionSubmit submission = new QuestionSubmit();
        submission.setLanguage(language);
        JudgeCase test = new JudgeCase();
        test.setInput("1 2");
        test.setOutput("3");
        JudgeInfo info = new JudgeInfo();
        info.setTime(time);
        info.setMemory(memory);
        JudgeContext ctx = new JudgeContext();
        ctx.setJudgeInfo(info);
        ctx.setQuestion(question);
        ctx.setQuestionSubmit(submission);
        ctx.setInputList(List.of("1 2"));
        ctx.setJudgeCaseList(List.of(test));
        ctx.setOutputList(List.of(output));
        return new JudgeManager().doJudge(ctx).getMessage();
    }

    @Test
    void evaluatesAnswersAndLimits() {
        assertEquals("Accepted", verdict("java", "3", 500, 1024));
        assertEquals("Wrong Answer", verdict("go", "4", 100, 10));
        assertEquals("超时", verdict("cpp", "3", 201, 10));
        assertEquals("内存溢出", verdict("java", "3", 50, 1025));
    }
}
