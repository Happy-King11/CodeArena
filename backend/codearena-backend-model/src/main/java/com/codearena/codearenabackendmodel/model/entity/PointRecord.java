package com.codearena.codearenabackendmodel.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 积分流水
 */
@Data
@TableName("point_record")
public class PointRecord implements Serializable {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;

    private String bizType;

    private String bizId;

    private Integer amount;

    private Date createTime;

    private static final long serialVersionUID = 1L;
}
