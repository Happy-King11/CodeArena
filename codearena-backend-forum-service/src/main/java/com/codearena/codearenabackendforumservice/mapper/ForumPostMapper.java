package com.codearena.codearenabackendforumservice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codearena.codearenabackendmodel.model.entity.ForumPost;
import org.apache.ibatis.annotations.*;

public interface ForumPostMapper extends BaseMapper<ForumPost> {

    @Select("SELECT * FROM forum_post WHERE id = #{id} AND isDelete = 0 FOR UPDATE")
    ForumPost lockPost(long id);
}
