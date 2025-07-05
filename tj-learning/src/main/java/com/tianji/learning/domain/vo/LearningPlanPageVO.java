package com.tianji.learning.domain.vo;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.po.LearningLesson;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Collections;
import java.util.List;

@EqualsAndHashCode(callSuper = true)
@Data
@ApiModel(description = "学习计划分页统计结果")
public class LearningPlanPageVO extends PageDTO<LearningPlanVO> {
    @ApiModelProperty("本周积分值")
    private Integer weekPoints;
    @ApiModelProperty("本周完成的计划数量")
    private Integer weekFinished;
    @ApiModelProperty("总的计划学习数量")
    private Integer weekTotalPlan;

    public LearningPlanPageVO() {
    }

    public LearningPlanPageVO pageInfo(Long total, Long pages, List<LearningPlanVO> list) {
        this.total = total;
        this.pages = pages;
        this.list = list;
        return this;
    }

    public LearningPlanPageVO pageInfo(PageDTO<LearningPlanVO> pageDTO) {
        this.total = pageDTO.getTotal();
        this.pages = pageDTO.getPages();
        this.list = pageDTO.getList();
        return this;
    }
    public static LearningPlanPageVO emptyPage(IPage<LearningLesson> p) {
        LearningPlanPageVO vo = new LearningPlanPageVO();
        // 从 Page 对象中获取总条数和总页数
        vo.total = p.getTotal();
        vo.pages = p.getPages();
        vo.list = Collections.emptyList();
        // 初始化其他属性为 0
        vo.weekPoints = 0;
        vo.weekFinished = 0;
        vo.weekTotalPlan = 0;
        return vo;
    }

}
