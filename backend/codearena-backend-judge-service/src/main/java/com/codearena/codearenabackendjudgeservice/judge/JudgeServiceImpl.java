package com.codearena.codearenabackendjudgeservice.judge;

import cn.hutool.json.JSONUtil;
import com.codearena.codearenabackendcommon.common.ErrorCode;
import com.codearena.codearenabackendcommon.exception.BusinessException;
import com.codearena.codearenabackendjudgeservice.judge.codesandbox.CodeSandbox;
import com.codearena.codearenabackendjudgeservice.judge.codesandbox.CodeSandboxFactory;
import com.codearena.codearenabackendjudgeservice.judge.codesandbox.CodeSandboxProxy;
import com.codearena.codearenabackendjudgeservice.judge.strategy.JudgeContext;
import com.codearena.codearenabackendmodel.model.codesandbox.ExecuteCodeRequest;
import com.codearena.codearenabackendmodel.model.codesandbox.ExecuteCodeResponse;
import com.codearena.codearenabackendmodel.model.codesandbox.JudgeInfo;
import com.codearena.codearenabackendmodel.model.dto.question.JudgeCase;
import com.codearena.codearenabackendmodel.model.entity.Question;
import com.codearena.codearenabackendmodel.model.entity.QuestionSubmit;
import com.codearena.codearenabackendmodel.model.enums.QuestionSubmitStatusEnum;
import com.codearena.codearenabackendserviceclient.service.QuestionFeignClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class JudgeServiceImpl implements JudgeService {

    @Resource
    private QuestionFeignClient questionFeignClient;

    @Resource
    private JudgeManager judgeManager;

    @Value("${codesandbox.type:remote}")
    private String type;

    @Value("${codesandbox.url}")
    private String url;

    @Value("${codesandbox.secret:}")
    private String secret;

    @Value("${codesandbox.timeout:30000}")
    private int timeout;


    @Override
    public QuestionSubmit doJudge(long questionSubmitId) {
        // 1）传入题目的提交 id，获取到对应的题目、提交信息（包含代码、编程语言等）
        QuestionSubmit questionSubmit = questionFeignClient.getQuestionSubmitById(questionSubmitId);
        if (questionSubmit == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "提交信息不存在");
        }
        Long questionId = questionSubmit.getQuestionId();
        Question question = questionFeignClient.getQuestionById(questionId);
        if (question == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "题目不存在");
        }
        // 2）如果题目提交状态不为等待中，就不用重复执行了
        if (!questionSubmit.getStatus().equals(QuestionSubmitStatusEnum.WAITING.getValue())) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "题目正在判题中");
        }
        // 3）更改判题（题目提交）的状态为 “判题中”，防止重复执行
        QuestionSubmit questionSubmitUpdate = new QuestionSubmit();
        questionSubmitUpdate.setId(questionSubmitId);
        questionSubmitUpdate.setStatus(QuestionSubmitStatusEnum.RUNNING.getValue());
        boolean update = questionFeignClient.updateQuestionSubmitById(questionSubmitUpdate);
        if (!update) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "题目状态更新错误");
        }
        try {
            JudgeInfo result = execute(questionSubmit, question);
            questionSubmitUpdate.setStatus(QuestionSubmitStatusEnum.SUCCEED.getValue());
            questionSubmitUpdate.setJudgeInfo(JSONUtil.toJsonStr(result));
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(getClass()).warn("执行评测失败 {}", questionSubmitId, e);
            questionSubmitUpdate.setStatus(QuestionSubmitStatusEnum.FAILED.getValue());
            questionSubmitUpdate.setJudgeInfo("{\"message\":\"系统错误\"}");
        }
        if (!questionFeignClient.updateQuestionSubmitById(questionSubmitUpdate)) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "判题结果已失效");
        }
        return questionFeignClient.getQuestionSubmitById(questionSubmitId);
    }

    private JudgeInfo execute(QuestionSubmit questionSubmit, Question question) {
        // 4）调用沙箱，获取到执行结果
        CodeSandbox codeSandbox = CodeSandboxFactory.newInstance(type, url, secret, timeout);
        codeSandbox = new CodeSandboxProxy(codeSandbox);
        String language = questionSubmit.getLanguage();
        String code = questionSubmit.getCode();
        // 获取输入用例
        String judgeCaseStr = question.getJudgeCase();
        List<JudgeCase> judgeCaseList = JSONUtil.toList(judgeCaseStr, JudgeCase.class);
        if (judgeCaseList == null || judgeCaseList.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "判题用例不能为空");
        }
        List<String> inputList = judgeCaseList.stream().map(JudgeCase::getInput).collect(Collectors.toList());
        ExecuteCodeRequest executeCodeRequest = ExecuteCodeRequest.builder()
                .code(code)
                .language(language)
                .inputList(inputList)
                .build();
        ExecuteCodeResponse executeCodeResponse = codeSandbox.executeCode(executeCodeRequest);
        if (!Integer.valueOf(2).equals(executeCodeResponse.getStatus())) {
            if (!Integer.valueOf(3).equals(executeCodeResponse.getStatus())) {
                throw new BusinessException(ErrorCode.API_REQUEST_ERROR);
            }
            JudgeInfo error = new JudgeInfo();
            String message = executeCodeResponse.getMessage();
            error.setMessage(message != null && (message.contains("编译") || message.toLowerCase().contains("compile"))
                    ? "编译错误" : "运行错误");
            return error;
        }
        List<String> outputList = executeCodeResponse.getOutputList();
        // 5）根据沙箱的执行结果，设置题目的判题状态和信息
        JudgeContext judgeContext = new JudgeContext();
        judgeContext.setJudgeInfo(executeCodeResponse.getJudgeInfo());
        judgeContext.setInputList(inputList);
        judgeContext.setOutputList(outputList);
        judgeContext.setJudgeCaseList(judgeCaseList);
        judgeContext.setQuestion(question);
        judgeContext.setQuestionSubmit(questionSubmit);
        JudgeInfo judgeInfo = judgeManager.doJudge(judgeContext);
        return judgeInfo;
    }
}
