package com.codearena.codearenabackendquestionservice.controller.inner;

import com.codearena.codearenabackendmodel.model.entity.Question;
import com.codearena.codearenabackendmodel.model.entity.QuestionSubmit;
import com.codearena.codearenabackendquestionservice.service.QuestionService;
import com.codearena.codearenabackendquestionservice.service.QuestionSubmitService;
import com.codearena.codearenabackendserviceclient.service.QuestionFeignClient;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

/**
 * 该服务仅内部调用，不提供给前端
 */
@RestController
@RequestMapping("/inner")
public class QuestionInnerController implements QuestionFeignClient {

    @Resource
    private QuestionService questionService;
    @Resource
    private QuestionSubmitService questionSubmitService;

    /**
     * 根据id获取题目
     * @param questionId
     * @return
     */
    @GetMapping("/get/id")
    @Override
    public Question getQuestionById(@RequestParam("questionId") long questionId){
        return questionService.getById(questionId);
    }

    @GetMapping("/question_submit/get/id")
    @Override
    public QuestionSubmit getQuestionSubmitById(@RequestParam("questionSubmitId") long questionSubmitId){
        return questionSubmitService.getById(questionSubmitId);
    }

    @Override
    @PostMapping("/question_submit/update")
    public boolean updateQuestionSubmitById(@RequestBody QuestionSubmit questionSubmit){
        return practiceService.record(questionSubmit);
    }


    @Resource
    private com.codearena.codearenabackendquestionservice.service.PracticeService practiceService;

    @Override
    public java.util.Map<String, Object> stats(long userId) {
        return practiceService.stats(userId);
    }

    @Override
    public boolean daily(long id, String date) {
        return practiceService.isDaily(id, date);
    }
}
