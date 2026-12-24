package com.codearena.codearenabackendjudgeservice.judge.strategy;

import com.codearena.codearenabackendmodel.model.codesandbox.JudgeInfo;
import com.codearena.codearenabackendmodel.model.dto.question.JudgeCase;
import com.codearena.codearenabackendmodel.model.entity.Question;
import com.codearena.codearenabackendmodel.model.entity.QuestionSubmit;
import lombok.Data;

import java.util.List;

/**
 * 上下文（用于定义在策略中传递的参数）
 */
@Data
public class JudgeContext {

    private JudgeInfo judgeInfo;

    private List<String> inputList;

    private List<String> outputList;

    private List<JudgeCase> judgeCaseList;

    private Question question;

    private QuestionSubmit questionSubmit;

}
