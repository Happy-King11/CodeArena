package com.codearena.codearenabackendmodel.model.dto.mall;

import lombok.Data;
import java.io.Serializable;

@Data
public class OrderAddRequest implements Serializable {

    private Long productId;

    private String requestId;

    private Long addressId;

    private Boolean fromCart;

    private Integer quantity;

    private static final long serialVersionUID = 1L;
}
