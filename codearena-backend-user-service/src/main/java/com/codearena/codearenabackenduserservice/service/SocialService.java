package com.codearena.codearenabackenduserservice.service;

import com.codearena.codearenabackendcommon.common.*;
import com.codearena.codearenabackendcommon.exception.*;
import com.codearena.codearenabackendcommon.constant.UserConstant;
import com.codearena.codearenabackendmodel.model.entity.*;
import com.codearena.codearenabackendmodel.model.vo.*;
import com.codearena.codearenabackendserviceclient.service.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.beans.factory.annotation.Value;
import javax.annotation.Resource;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import static com.codearena.codearenabackendcommon.exception.ThrowUtils.throwIf;
import static com.codearena.codearenabackendcommon.common.ErrorCode.*;
import com.codearena.codearenabackendserviceclient.manager.CacheManager;
import com.codearena.codearenabackenduserservice.config.NotificationSocket;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@Service
public class SocialService implements CommandLineRunner {

    @Resource
    private UserService userService;

    @Resource
    private JdbcTemplate db;

    @Resource
    private StringRedisTemplate redis;

    @Resource
    private QuestionFeignClient questionFeignClient;

    @Resource
    private MallFeignClient mallFeignClient;

    @Resource
    private NotificationSocket notificationSocket;

    @Value("${CODEARENA_ADMIN_ACCOUNT:}")
    private String admin;

    @Value("${CODEARENA_ADMIN_PASSWORD:}")
    private String password;

    @Override
    public void run(String... args) {
        if (admin.isBlank() || userService.lambdaQuery().eq(User::getUserAccount, admin).count() > 0) {
            return;
        }
        throwIf(admin.length() < 4 || password.length() < 8 ||
                password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72, PARAMS_ERROR);
        User user = new User();
        user.setUserAccount(admin);
        user.setUserPassword(new BCryptPasswordEncoder().encode(password));
        user.setUserRole(UserConstant.ADMIN_ROLE);
        user.setUserName("CodeArena");
        userService.save(user);
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean follow(long userId, long followId, boolean active) {
        throwIf(userId == followId || userService.getById(followId) == null, PARAMS_ERROR);
        if (active) {
            db.update("INSERT IGNORE INTO user_follow(userId,followId) VALUES(?,?)", userId, followId);
        } else {
            db.update("DELETE FROM user_follow WHERE userId=? AND followId=?", userId, followId);
        }
        CacheManager.afterCommit(() -> redis.delete("codearena:following:" + userId));
        return true;
    }

    public List<Long> followList(long userId, boolean fans) {
        return db.queryForList(fans ? "SELECT userId FROM user_follow WHERE followId=?" :
                "SELECT followId FROM user_follow WHERE userId=?", Long.class, userId);
    }

    private String following(long id) {
        String key = "codearena:following:" + id;
        if (!Boolean.TRUE.equals(redis.hasKey(key))) {
            List<String> ids = followList(id, false).stream().map(String::valueOf).collect(Collectors.toList());
            ids.add("0");
            redis.opsForSet().add(key, ids.toArray(new String[0]));
            redis.expire(key, Duration.ofMinutes(10));
        }
        return key;
    }

    public Set<String> common(long userId, long other) {
        Set<String> ids = new HashSet<>(redis.opsForSet().intersect(following(userId), following(other)));
        ids.remove("0");
        return ids;
    }

    public Map<String, Object> profile(long id) {
        User user = userService.getById(id);
        throwIf(user == null, NOT_FOUND_ERROR);
        Map<String, Object> result = new HashMap<>(questionFeignClient.stats(id));
        result.put("user", userService.getUserVO(user));
        result.put("streak", mallFeignClient.streak(id));
        result.put("fans", followList(id, true).size());
        return result;
    }

    public boolean notifyUser(long id, String event, String message) {
        if (db.update("INSERT IGNORE INTO user_message(id,userId,content,eventKey) VALUES(?,?,?,?)",
                com.baomidou.mybatisplus.core.toolkit.IdWorker.getId(), id, message, event) == 1) {
            notificationSocket.send(id, message);
        }
        return true;
    }

    public List<Map<String, Object>> messages(long userId) {
        return db.queryForList("SELECT id,content,isRead,createTime FROM user_message WHERE userId=? ORDER BY id DESC LIMIT 100", userId);
    }

    public long visitors() {
        return redis.opsForHyperLogLog().size("codearena:uv:" + LocalDate.now(ZoneId.of("Asia/Shanghai")));
    }

    public boolean read(long userId, long id) {
        return db.update("UPDATE user_message SET isRead=1 WHERE id=? AND userId=?", id, userId) == 1;
    }
}
