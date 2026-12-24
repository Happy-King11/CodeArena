package com.codearena.codearenabackendmodel.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 兑换订单，保留商品名和成交积分
 */
@Data
@TableName("mall_order")
public class MallOrder implements Serializable {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;

    private Long productId;

    private String productName;

    private Integer price;

    private String requestId;

    private String status;

    private Date createTime;

    private static final long serialVersionUID = 1L;
    private String address;
    private String tracking;
    private Long activityId;
}
