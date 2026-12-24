package com.codearena.codearenabackendmallservice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codearena.codearenabackendmodel.model.entity.PointRecord;
import org.apache.ibatis.annotations.*;

public interface PointRecordMapper extends BaseMapper<PointRecord> {

    @Insert("INSERT INTO point_account(userId, balance) VALUES (#{userId}, 0) " +
            "ON DUPLICATE KEY UPDATE balance = balance")
    void ensureAccount(long userId);

    @Select("SELECT balance FROM point_account WHERE userId = #{userId} FOR UPDATE")
    long lockBalance(long userId);

    @Select("SELECT balance FROM point_account WHERE userId = #{userId}")
    Long getBalance(long userId);

    @Update("UPDATE point_account SET balance = balance + #{amount} WHERE userId = #{userId} " +
            "AND balance + #{amount} >= 0")
    int changeBalance(@Param("userId") long userId, @Param("amount") int amount);
}
