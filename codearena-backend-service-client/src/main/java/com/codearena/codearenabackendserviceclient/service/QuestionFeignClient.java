package com.codearena.codearenabackendserviceclient.service;

import com.codearena.codearenabackendmodel.model.entity.Question;
import com.codearena.codearenabackendmodel.model.entity.QuestionSubmit;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;


/**
* @author 李鱼皮
* @description 针对表【question(题目)】的数据库操作Service
* @createDate 2023-08-07 20:58:00
*/
@FeignClient(name = "codearena-backend-question-service", path = "/api/question/inner")
public interface QuestionFeignClient{

    /**
     * 根据id获取题目
     * @param questionId
     * @return
     */
    @GetMapping("/get/id")
    Question getQuestionById(@RequestParam("questionId") long questionId);

    @GetMapping("/question_submit/get/id")
    QuestionSubmit getQuestionSubmitById(@RequestParam("questionSubmitId") long questionSubmitId);

    @PostMapping("/question_submit/update")
    boolean updateQuestionSubmitById(@RequestBody QuestionSubmit questionSubmit);

    @GetMapping("/stats")
    java.util.Map<String, Object> stats(@RequestParam("userId") long userId);

    @GetMapping("/daily")
    boolean daily(@RequestParam("id") long id, @RequestParam("date") String date);
}
