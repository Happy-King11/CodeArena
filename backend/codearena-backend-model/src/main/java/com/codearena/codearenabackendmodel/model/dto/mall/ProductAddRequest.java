package com.codearena.codearenabackendmodel.model.dto.mall;

import lombok.Data;
import java.io.Serializable;

@Data
public class ProductAddRequest implements Serializable {

    private String name;

    private Long categoryId;

    private Integer price;

    private Integer stock;

    private Boolean physical;

    private static final long serialVersionUID = 1L;
}
