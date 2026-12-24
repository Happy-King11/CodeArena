package com.codearena.codearenabackendmodel.model.dto.mall;

import lombok.Data;
import java.io.Serializable;
import com.codearena.codearenabackendcommon.common.PageRequest;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ProductQueryRequest extends PageRequest implements Serializable {

    private Long categoryId;
    private Boolean onSale;

    private String name;

    private static final long serialVersionUID = 1L;
}
