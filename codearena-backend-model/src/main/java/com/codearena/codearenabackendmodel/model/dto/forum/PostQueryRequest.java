package com.codearena.codearenabackendmodel.model.dto.forum;

import lombok.Data;
import java.io.Serializable;
import com.codearena.codearenabackendcommon.common.PageRequest;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class PostQueryRequest extends PageRequest implements Serializable {

    private Long questionId;

    private Long userId;

    private Boolean hot;

    private String keyword;

    private Boolean favourite;

    private static final long serialVersionUID = 1L;
}
