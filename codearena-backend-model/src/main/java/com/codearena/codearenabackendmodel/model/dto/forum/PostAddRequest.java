package com.codearena.codearenabackendmodel.model.dto.forum;

import lombok.Data;

import java.io.Serializable;

/**
 * 发布讨论
 */
@Data
public class PostAddRequest implements Serializable {

    private Long questionId;

    private String title;

    private String content;

    private static final long serialVersionUID = 1L;
}
