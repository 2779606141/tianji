package com.tianji.learning.mapper;

import com.tianji.learning.domain.po.LearningLesson;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.lettuce.core.dynamic.annotation.Param;

/**
 * <p>
 * 学生课程表 Mapper 接口
 * </p>
 *
 * @author 虎哥
 * @since 2025-06-29
 */
public interface LearningLessonMapper extends BaseMapper<LearningLesson> {
    Integer queryTotalPlan(@Param("userId") Long userId);
}
