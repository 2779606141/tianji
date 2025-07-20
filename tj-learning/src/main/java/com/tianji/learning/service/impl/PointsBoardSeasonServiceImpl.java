package com.tianji.learning.service.impl;

import com.tianji.common.utils.BeanUtils;
import com.tianji.learning.domain.po.PointsBoardSeason;
import com.tianji.learning.domain.vo.PointsBoardSeasonVO;
import com.tianji.learning.mapper.PointsBoardSeasonMapper;
import com.tianji.learning.service.IPointsBoardSeasonService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2025-07-10
 */
@Service
public class PointsBoardSeasonServiceImpl extends ServiceImpl<PointsBoardSeasonMapper, PointsBoardSeason> implements IPointsBoardSeasonService {

    @Override
    public List<PointsBoardSeasonVO> queryBoardSeason() {
        List<PointsBoardSeasonVO> pointsBoardSeasonVOS = new ArrayList<>();
        List<PointsBoardSeason> pointsBoardSeasons = getBaseMapper().selectList(null);
        for (PointsBoardSeason pointsBoardSeason : pointsBoardSeasons) {
            PointsBoardSeasonVO pointsBoardSeasonVO = BeanUtils.copyProperties(pointsBoardSeason, PointsBoardSeasonVO.class);
            pointsBoardSeasonVOS.add(pointsBoardSeasonVO);
        }
        return pointsBoardSeasonVOS;
    }

    @Override
    public Integer querySeasonByTime(LocalDateTime time) {
        Optional<PointsBoardSeason> optional = lambdaQuery()
                .le(PointsBoardSeason::getBeginTime, time)
                .ge(PointsBoardSeason::getEndTime, time)
                .oneOpt();
        return optional.map(PointsBoardSeason::getId).orElse(null);
    }
}
