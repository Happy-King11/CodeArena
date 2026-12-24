package com.codearena.codearenabackendmodel.model.dto.mall;

import lombok.Data;
import java.io.Serializable;

@Data
public class SeckillAddRequest implements Serializable {

    private long productId;

    private int stock;

    private int price;

    private long startAt;

    private long endAt;

    private static final long serialVersionUID = 1L;
}
