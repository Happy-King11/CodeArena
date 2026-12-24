package com.codearena.codearenabackendmodel.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 讨论帖，questionId 为空时是公共讨论
 */
@Data
@TableName("forum_post")
public class ForumPost implements Serializable {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;

    private Long questionId;

    private String title;

    private String content;

    private Integer thumbNum;

    private Date createTime;

    @TableLogic
    private Integer isDelete;

    private static final long serialVersionUID = 1L;
    private String status;
    private Boolean featured;
    private Boolean rewarded;
}
