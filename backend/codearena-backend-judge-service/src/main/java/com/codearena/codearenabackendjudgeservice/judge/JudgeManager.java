package com.codearena.codearenabackendjudgeservice.judge;

import com.codearena.codearenabackendjudgeservice.judge.strategy.DefaultJudgeStrategy;
import com.codearena.codearenabackendjudgeservice.judge.strategy.JavaLanguageJudgeStrategy;
import com.codearena.codearenabackendjudgeservice.judge.strategy.JudgeContext;
import com.codearena.codearenabackendjudgeservice.judge.strategy.JudgeStrategy;
import com.codearena.codearenabackendmodel.model.codesandbox.JudgeInfo;
import com.codearena.codearenabackendmodel.model.entity.QuestionSubmit;
import org.springframework.stereotype.Service;

/**
 * 判题管理（简化调用）
 */
@Service
public class JudgeManager {

    /**
     * 执行判题
     *
     * @param judgeContext
     * @return
     */
    JudgeInfo doJudge(JudgeContext judgeContext) {
        QuestionSubmit questionSubmit = judgeContext.getQuestionSubmit();
        String language = questionSubmit.getLanguage();
        JudgeStrategy judgeStrategy = new DefaultJudgeStrategy();
        if ("java".equals(language)) {
            judgeStrategy = new JavaLanguageJudgeStrategy();
        }
        return judgeStrategy.doJudge(judgeContext);
    }

}
