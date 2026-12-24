package com.codearena.codearenabackendmodel.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 积分商品
 */
@Data
@TableName("mall_product")
public class MallProduct implements Serializable {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    private Integer price;

    private Integer stock;

    private Boolean onSale;

    private Date createTime;

    private static final long serialVersionUID = 1L;
    private Long categoryId;
    private Boolean physical;
}
