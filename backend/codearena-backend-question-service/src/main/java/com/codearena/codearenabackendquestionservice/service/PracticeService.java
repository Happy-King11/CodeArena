package com.codearena.codearenabackendquestionservice.service;

import com.codearena.codearenabackendcommon.common.*;
import com.codearena.codearenabackendcommon.exception.*;
import com.codearena.codearenabackendmodel.model.entity.*;
import com.codearena.codearenabackendmodel.model.vo.*;
import com.codearena.codearenabackendserviceclient.service.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.beans.factory.annotation.Value;
import javax.annotation.Resource;
import java.time.*;
import java.util.*;
import lombok.extern.slf4j.Slf4j;
import static com.codearena.codearenabackendcommon.exception.ThrowUtils.throwIf;
import static com.codearena.codearenabackendcommon.common.ErrorCode.*;
import com.codearena.codearenabackendserviceclient.manager.CacheManager;
import cn.hutool.json.JSONUtil;
import com.codearena.codearenabackendmodel.model.enums.JudgeInfoMessageEnum;
import com.codearena.codearenabackendmodel.model.codesandbox.JudgeInfo;

@Service
@Slf4j
public class PracticeService {

    @Resource
    private JdbcTemplate db;

    @Resource
    private QuestionService questionService;

    @Resource
    private QuestionSubmitService questionSubmitService;

    @Resource
    private MallFeignClient mallFeignClient;

    @Resource
    private UserFeignClient userFeignClient;

    @Resource
    private StringRedisTemplate redis;

    @Resource
    private CacheManager cache;

    public boolean isDaily(long id, String date) {
        return db.queryForObject("SELECT COUNT(*) FROM daily_question WHERE dayDate=? AND questionId=?",
                Integer.class, date, id) == 1;
    }

    public QuestionVO daily() {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        db.update("INSERT IGNORE INTO daily_question(dayDate,questionId) SELECT ?,id FROM question " +
                "WHERE isDelete=0 ORDER BY CRC32(CONCAT(id,?)) LIMIT 1", today, today);
        List<Long> ids = db.queryForList("SELECT questionId FROM daily_question WHERE dayDate=?", Long.class, today);
        throwIf(ids.isEmpty(), NOT_FOUND_ERROR);
        Question question = questionService.getById(ids.get(0));
        throwIf(question == null, NOT_FOUND_ERROR);
        return QuestionVO.objToVo(question);
    }

    public Map<String, Object> stats(long id) {
        Map<String, Object> result = new HashMap<>();
        result.put("solved", db.queryForObject("SELECT COUNT(*) FROM question_solve WHERE userId=?", Long.class, id));
        result.put("submissions", db.queryForObject("SELECT COUNT(*) FROM question_submit WHERE userId=?", Long.class, id));
        result.put("calendar", db.queryForList("SELECT DATE(createTime) AS dayDate,COUNT(*) AS total FROM question_submit " +
                "WHERE userId=? GROUP BY DATE(createTime) ORDER BY dayDate DESC LIMIT 366", id));
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean mark(long userId, long id, boolean favourite, boolean active) {
        String table = favourite ? "question_favour" : "question_thumb";
        String counter = favourite ? "favourNum" : "thumbNum";
        throwIf(questionService.getById(id) == null, NOT_FOUND_ERROR);
        int rows = db.update(active ? "INSERT IGNORE INTO " + table + "(userId,questionId) VALUES(?,?)"
                : "DELETE FROM " + table + " WHERE userId=? AND questionId=?", userId, id);
        if (rows == 1) {
            db.update("UPDATE question SET " + counter + "=" + counter + "+? WHERE id=?", active ? 1 : -1, id);
            cache.invalidate("codearena:question:" + id);
        }
        return true;
    }

    public List<Long> list(long userId, boolean solved) {
        return db.queryForList("SELECT questionId FROM " + (solved ? "question_solve" : "question_favour")
                + " WHERE userId=? ORDER BY createTime DESC", Long.class, userId);
    }

    /** 状态转换、首次通过及待发送事件共用一次提交。 */
    @Transactional(rollbackFor = Exception.class)
    public boolean record(QuestionSubmit update) {
        long id = update.getId();
        int status = update.getStatus();
        if (status == 1) {
            return db.update("UPDATE question_submit SET status=1 WHERE id=? AND status=0 AND isDelete=0", id) == 1;
        }
        throwIf(status != 2 && status != 3, PARAMS_ERROR);
        if (db.update("UPDATE question_submit SET status=?,judgeInfo=? WHERE id=? AND status=1",
                status, update.getJudgeInfo(), id) != 1) {
            return false;
        }
        QuestionSubmit submit = questionSubmitService.getById(id);
        long qid = submit.getQuestionId();
        JudgeInfo info = JSONUtil.toBean(update.getJudgeInfo(), JudgeInfo.class);
        boolean accepted = status == 2 && JudgeInfoMessageEnum.ACCEPTED.getValue().equals(info.getMessage());
        if (accepted) {
            db.update("UPDATE question SET acceptedNum=acceptedNum+1 WHERE id=?", qid);
            db.update("INSERT IGNORE INTO question_solve(userId,questionId,submitId) VALUES(?,?,?)",
                    submit.getUserId(), qid, id);
        }
        db.update("INSERT INTO question_reward_event(submitId,sent) VALUES(?,?)", id, accepted ? 0 : 1);
        cache.invalidate("codearena:question:" + qid);
        CacheManager.afterCommit(() -> redis.opsForValue().setBit("codearena:practice:" + submit.getUserId() + ":"
                + YearMonth.now(ZoneId.of("Asia/Shanghai")), LocalDate.now(ZoneId.of("Asia/Shanghai")).getDayOfMonth() - 1, true));
        return true;
    }

    @Scheduled(fixedDelay = 5000)
    public void deliver() {
        if (!deliveryEnabled) {
            return;
        }
        db.update("UPDATE question_submit SET status=3,judgeInfo=? WHERE status IN (0,1) " +
                "AND updateTime < DATE_SUB(NOW(), INTERVAL 2 MINUTE)", "{\"message\":\"判题超时\"}");
        for (long id : db.queryForList("SELECT submitId FROM question_reward_event WHERE sent=0 OR notified=0 " +
                "ORDER BY attempts,submitId LIMIT 50", Long.class)) {
            db.update("UPDATE question_reward_event SET attempts=attempts+1 WHERE submitId=?", id);
            try {
                QuestionSubmit submit = questionSubmitService.getById(id);
                if (userFeignClient.notifyUser(submit.getUserId(), "judge:" + id, "判题完成 " + id + " " +
                        JSONUtil.toBean(submit.getJudgeInfo(), JudgeInfo.class).getMessage())) {
                    db.update("UPDATE question_reward_event SET notified=1 WHERE submitId=?", id);
                }
            } catch (RuntimeException e) {
                log.warn("稍后重试判题通知 {}", id, e);
            }
            try {
                if (db.queryForObject("SELECT sent FROM question_reward_event WHERE submitId=?", Integer.class, id) == 0
                        && mallFeignClient.reward(id)) {
                    db.update("UPDATE question_reward_event SET sent=1 WHERE submitId=?", id);
                }
            } catch (RuntimeException e) {
                log.warn("稍后重试积分奖励 {}", id, e);
            }
        }
    }
    @Value("${codearena.delivery-enabled:true}")
    private boolean deliveryEnabled;
}
