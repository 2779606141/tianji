package com.tianji.learning.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.domain.query.PageQuery;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.LearningPlanDTO;
import com.tianji.learning.domain.vo.LearningLessonVO;
import com.tianji.learning.domain.vo.LearningPlanPageVO;
import com.tianji.learning.service.ILearningLessonService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * <p>
 * 学生课程表 前端控制器
 * </p>
 *
 * @author 虎哥
 * @since 2025-06-29
 */
@Api(tags = "我的课表相关接口")
@RestController
@RequestMapping("/lessons")
@RequiredArgsConstructor
public class LearningLessonController {

    private final ILearningLessonService lessonService;

    @ApiOperation("查询我的课表，排序字段 latest_learn_time:学习时间排序，create_time:购买时间排序")
    @GetMapping("/page")
    public PageDTO<LearningLessonVO> queryMyLessons(PageQuery query) {
        return lessonService.queryMyLessons(query);
    }

    @GetMapping("/now")
    @ApiOperation("查询我正在学习的课程")
    public LearningLessonVO queryMyCurrentLesson() {
        return lessonService.queryMyCurrentLesson();
    }

    @ApiOperation("删除我的课表中的指定单一课程")
    @DeleteMapping("/{courseId}")
    public void removeMySingleLesson(@PathVariable Long courseId) {
        lessonService.removeUserSingleLesson(courseId);
    }

    @ApiOperation("根据课程id，检查当前用户的课表中是否有该课程，课程状态是否有效")
    @GetMapping("/{courseId}/valid")
    public Long checkLessonValid(@PathVariable Long courseId) {
        return lessonService.checkLessonValid(courseId);
    }

    @ApiOperation("根据课程id，查询当前用户的课表中是否有该课程，若有则返回课程学习进度、有效期等信息")
    @GetMapping("/{courseId}")
    public LearningLessonVO queryLessonInfoByCourseId(@PathVariable Long courseId) {
        return lessonService.queryLessonInfoByCourseId(courseId);
    }

    @ApiOperation("统计指定课程的学习人数")
    @GetMapping("/{courseId}/count")
    public Integer countLearningUsersByCourseId(@PathVariable Long courseId) {
        return lessonService.countLearningUsersByCourseId(courseId);
    }

    @ApiOperation("创建学习计划")
    @PostMapping("/plans")
    public void createLearningPlans(@Valid @RequestBody LearningPlanDTO planDTO){
        lessonService.createLearningPlan(planDTO.getCourseId(), planDTO.getFreq());
    }

    @ApiOperation("查询我的学习计划")
    @GetMapping("/plans")
    public LearningPlanPageVO queryMyPlans(PageQuery query){
        return lessonService.queryMyPlans(query);
    }

}
