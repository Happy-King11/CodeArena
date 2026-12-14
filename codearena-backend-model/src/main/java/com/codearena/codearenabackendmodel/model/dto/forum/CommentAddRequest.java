package com.codearena.codearenabackendmodel.model.dto.forum;

import lombok.Data;

import java.io.Serializable;

/**
 * 发布评论
 */
@Data
public class CommentAddRequest implements Serializable {

    private Long postId;

    private Long parentId;

    private String content;

    private static final long serialVersionUID = 1L;
}
