package com.codearena.codearenabackendmodel.model.dto.forum;

import lombok.Data;
import java.io.Serializable;

@Data
public class PostEditRequest implements Serializable {

    private long id;

    private String title;

    private String content;

    private static final long serialVersionUID = 1L;
}
