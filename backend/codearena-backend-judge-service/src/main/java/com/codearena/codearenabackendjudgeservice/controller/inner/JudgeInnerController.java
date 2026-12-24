package com.codearena.codearenabackendjudgeservice.controller.inner;

import com.codearena.codearenabackendjudgeservice.judge.JudgeService;
import com.codearena.codearenabackendmodel.model.entity.QuestionSubmit;
import com.codearena.codearenabackendserviceclient.service.JudgeFeignClient;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;

/**
 * 该服务仅内部调用，不提供给前端
 */
@RestController
@RequestMapping("/inner")
public class JudgeInnerController implements JudgeFeignClient {

    @Resource
    private JudgeService judgeService;;

    /**
     * 判题
     * @param questionSubmitId
     * @return
     */
    public QuestionSubmit doJudge(long questionSubmitId){
        return judgeService.doJudge(questionSubmitId);
    }
}
