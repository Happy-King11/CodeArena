package com.codearena.codearenabackendmodel.model.dto.forum;

import com.codearena.codearenabackendcommon.common.PageRequest;
import lombok.EqualsAndHashCode;
import lombok.Data;

import java.io.Serializable;

/**
 * 按帖子查询评论
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CommentQueryRequest extends PageRequest implements Serializable {

    private Long postId;

    private static final long serialVersionUID = 1L;
}
