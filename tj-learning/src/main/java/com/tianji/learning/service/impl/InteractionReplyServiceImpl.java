package com.tianji.learning.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tianji.api.client.remark.RemarkClient;
import com.tianji.api.client.user.UserClient;
import com.tianji.api.dto.user.UserDTO;
import com.tianji.common.autoconfigure.mq.RabbitMqHelper;
import com.tianji.common.constants.MqConstants;
import com.tianji.common.domain.dto.PageDTO;
import com.tianji.common.exceptions.BadRequestException;
import com.tianji.common.exceptions.BizIllegalException;
import com.tianji.common.utils.BeanUtils;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.domain.dto.ReplyDTO;
import com.tianji.learning.domain.po.InteractionQuestion;
import com.tianji.learning.domain.po.InteractionReply;
import com.tianji.learning.domain.po.LearningLesson;
import com.tianji.learning.domain.query.ReplyPageQuery;
import com.tianji.learning.domain.vo.ReplyVO;
import com.tianji.learning.enums.QuestionStatus;
import com.tianji.learning.mapper.InteractionQuestionMapper;
import com.tianji.learning.mapper.InteractionReplyMapper;
import com.tianji.learning.mq.message.SignInMessage;
import com.tianji.learning.service.IInteractionReplyService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import  com.tianji.api.constants.RedisConstants;

import java.util.*;
import java.util.stream.Collectors;

/**
 * <p>
 * 互动问题的回答或评论 服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2025-07-05
 */
@Service
@RequiredArgsConstructor
public class InteractionReplyServiceImpl extends ServiceImpl<InteractionReplyMapper, InteractionReply> implements IInteractionReplyService {

    private final InteractionQuestionMapper questionMapper;
    private final UserClient userClient;
    private final RemarkClient remarkClient;
    private final StringRedisTemplate redisTemplate;
    private final RabbitMqHelper mqHelper;

    @Override
    public void addReply(ReplyDTO replyDTO) {
        InteractionReply reply = BeanUtils.copyProperties(replyDTO, InteractionReply.class);
        Long userId = UserContext.getUser();
        reply.setUserId(userId);
        save(reply);
        InteractionQuestion question = questionMapper.selectById(reply.getQuestionId());
        if (question == null) {
            throw new BizIllegalException("参数异常");
        }
        // 根据answerId是否为null判断是回答还是评论，如果是需要在`interaction_question`中记录最新一次回答的id
        if (reply.getAnswerId() == null) {    // answerId为null表示当前是回答
            question.setLatestAnswerId(reply.getId());  // 更新问题的最新回答id
            question.setAnswerTimes(question.getAnswerTimes() + 1);   // 该问题的回答数量+1
        } else {     // 如果是评论
            // 获取评论关联的回答
            InteractionReply interactionReply = this.getById(reply.getAnswerId());
            interactionReply.setReplyTimes(interactionReply.getReplyTimes() + 1);   // 该回答的评论数量+1
            // 更新评论关联的回答
            this.updateById(interactionReply);
        }
        // 如果是学生提交，则需要更新问题状态为未查看
        if (replyDTO.getIsStudent()) {
            question.setStatus(QuestionStatus.UN_CHECK);
        }
        // 发送MQ消息，新增积分
        mqHelper.send(MqConstants.Exchange.LEARNING_EXCHANGE,
                MqConstants.Key.WRITE_REPLY,
                SignInMessage.of(userId,5));    // 一个问题+5积分
        // 更新问题
        questionMapper.updateById(question);
    }

    @Override
    public PageDTO<ReplyVO> pageUser(ReplyPageQuery query) {
        Long QuestionId = query.getQuestionId();
        Long AnswerId = query.getAnswerId();
        if (QuestionId == null && AnswerId == null) {
            throw new BizIllegalException("参数异常");
        }
        Page<InteractionReply> page=lambdaQuery().eq(InteractionReply::getUserId, UserContext.getUser())
                .eq(QuestionId!=null,InteractionReply::getQuestionId, query.getQuestionId())
               .eq(AnswerId!=null, InteractionReply::getAnswerId, query.getAnswerId())
               .page(query.toMpPageDefaultSortByCreateTimeDesc());
        List<InteractionReply> records = page.getRecords();
        if (CollUtils.isEmpty(records)) {
            return PageDTO.empty(page);
        }
        // 关联用户信息，先收集用户id，封装到map
        List<Long> userIds = new ArrayList<>();
        List<Long> targetUserIds = new ArrayList<>();   // 目标用户id
        List<Long> targetReplyIds = new ArrayList<>();   // 目标回复id
        for (InteractionReply reply : records) {
            if (!reply.getAnonymity()) { // 非匿名用户需要查询
                userIds.add(reply.getUserId());
                // userIds.add(reply.getTargetUserId());
            }
            // "target_user_id"字段默认值为0，查询评论时生效
            if (reply.getTargetUserId() != null && reply.getTargetUserId() > 0) {
                targetUserIds.add(reply.getTargetUserId());
            }
            // "target_reply_id"字段默认值为0，查询评论时生效
            if (reply.getTargetReplyId() != null && reply.getTargetReplyId() > 0) {
                targetReplyIds.add(reply.getTargetReplyId());
            }
        }
        // 查询目标回复列表并封装为Map
        Map<Long, InteractionReply> targetReplyMap = new HashMap<>();
        // targetReplyIds不为空，去查询数据库
        if (!CollUtil.isEmpty(targetReplyIds)) {
            // 查询目标评论，并封装为Map
            List<InteractionReply> targetReplies = listByIds(targetReplyIds);
            targetReplyMap = targetReplies.stream().collect(Collectors.toMap(InteractionReply::getId, reply -> reply));

        }
        // 查询用户和目标回复用户并封装为Map
        Map<Long, UserDTO> userMap = new HashMap<>(userIds.size());
        if(CollUtils.isNotEmpty(userIds)) {
            List<UserDTO> users = userClient.queryUserByIds(userIds);
            userMap = users.stream()
                    .collect(Collectors.toMap(UserDTO::getId, u -> u));
        }
        Map<Long, UserDTO> targetUserMap = new HashMap<>(targetUserIds.size());
        if(CollUtils.isNotEmpty(targetUserIds)) {
            List<UserDTO> targetUsers = userClient.queryUserByIds(targetUserIds);
            targetUserMap = targetUsers.stream()
                    .collect(Collectors.toMap(UserDTO::getId, u -> u));
        }
        // 保存结果
        List<ReplyVO> replyVOS = new ArrayList<>();
        for (InteractionReply reply : records) {
            ReplyVO replyVO = BeanUtil.toBean(reply, ReplyVO.class);
            UserDTO userDTO = userMap.getOrDefault(reply.getUserId(), null);
            // 如果当前回答或评论匿名，不进行赋值
            if (!replyVO.getAnonymity() && userDTO != null) {
                replyVO.setUserIcon(userDTO.getIcon()); // 回答人头像
                replyVO.setUserName(userDTO.getName()); // 回答人昵称
                replyVO.setUserType(userDTO.getType()); // 回答人类型
            }
            UserDTO targetUserDTO = targetUserMap.getOrDefault(reply.getTargetUserId(), null);
            InteractionReply targetReply = targetReplyMap.getOrDefault(reply.getTargetReplyId(), null);
            // 如果目标评论匿名，不进行赋值
            if (targetReply != null && !targetReply.getAnonymity() && targetUserDTO != null) {    // 目标回复非匿名才赋值
                replyVO.setTargetUserName(targetUserDTO.getName()); // 目标用户昵称
            }
            String key = RedisConstants.LIKES_BIZ_KEY_PREFIX + reply.getId();
            Long likedTimes = redisTemplate.opsForSet().size(key);
            if (likedTimes != null){
                replyVO.setLikedTimes(likedTimes.intValue());
            }
            replyVOS.add(replyVO);
        }
        // 返回结果
        return PageDTO.of(page, replyVOS);
    }

    @Override
    public PageDTO<ReplyVO> pageAdmin(ReplyPageQuery query) {
        Long QuestionId = query.getQuestionId();
        Long AnswerId = query.getAnswerId();
        if (QuestionId == null && AnswerId == null) {
            throw new BizIllegalException("参数异常");
        }
        Page<InteractionReply> page=lambdaQuery().eq(InteractionReply::getUserId, UserContext.getUser())
                .eq(QuestionId!=null,InteractionReply::getQuestionId, query.getQuestionId())
                .eq(AnswerId!=null, InteractionReply::getAnswerId, query.getAnswerId())
                .page(query.toMpPageDefaultSortByCreateTimeDesc());
        List<InteractionReply> records = page.getRecords();
        if (CollUtils.isEmpty(records)) {
            return PageDTO.empty(page);
        }
        // 关联用户信息，先收集用户id，封装到map
        List<Long> userIds = new ArrayList<>();
        List<Long> targetUserIds = new ArrayList<>();   // 目标用户id
        List<Long> targetReplyIds = new ArrayList<>();   // 目标回复id
        for (InteractionReply reply : records) {
            userIds.add(reply.getUserId());
            // "target_user_id"字段默认值为0，查询评论时生效
            if (reply.getTargetUserId() != null && reply.getTargetUserId() > 0) {
                targetUserIds.add(reply.getTargetUserId());
            }
            // "target_reply_id"字段默认值为0，查询评论时生效
            if (reply.getTargetReplyId() != null && reply.getTargetReplyId() > 0) {
                targetReplyIds.add(reply.getTargetReplyId());
            }
        }
        // 查询目标回复列表并封装为Map
        Map<Long, InteractionReply> targetReplyMap = new HashMap<>();
        // targetReplyIds不为空，去查询数据库
        if (!CollUtil.isEmpty(targetReplyIds)) {
            // 查询目标评论，并封装为Map
            List<InteractionReply> targetReplies = listByIds(targetReplyIds);
            targetReplyMap = targetReplies.stream().collect(Collectors.toMap(InteractionReply::getId, reply -> reply));

        }
        // 查询用户和目标回复用户并封装为Map
        Map<Long, UserDTO> userMap = new HashMap<>(userIds.size());
        if(CollUtils.isNotEmpty(userIds)) {
            List<UserDTO> users = userClient.queryUserByIds(userIds);
            userMap = users.stream()
                    .collect(Collectors.toMap(UserDTO::getId, u -> u));
        }
        Map<Long, UserDTO> targetUserMap = new HashMap<>(targetUserIds.size());
        if(CollUtils.isNotEmpty(targetUserIds)) {
            List<UserDTO> targetUsers = userClient.queryUserByIds(targetUserIds);
            targetUserMap = targetUsers.stream()
                    .collect(Collectors.toMap(UserDTO::getId, u -> u));
        }
        // 保存结果
        List<ReplyVO> replyVOS = new ArrayList<>();
        for (InteractionReply reply : records) {
            ReplyVO replyVO = BeanUtil.toBean(reply, ReplyVO.class);
            UserDTO userDTO = userMap.getOrDefault(reply.getUserId(), null);
            if (userDTO != null) {
                replyVO.setUserIcon(userDTO.getIcon()); // 回答人头像
                replyVO.setUserName(userDTO.getName()); // 回答人昵称
                replyVO.setUserType(userDTO.getType()); // 回答人类型
            }
            UserDTO targetUserDTO = targetUserMap.getOrDefault(reply.getTargetUserId(), null);
            InteractionReply targetReply = targetReplyMap.getOrDefault(reply.getTargetReplyId(), null);
            if (targetReply != null&& targetUserDTO != null) {
                replyVO.setTargetUserName(targetUserDTO.getName()); // 目标用户昵称
            }
            String key = RedisConstants.LIKES_BIZ_KEY_PREFIX + reply.getId();
            Long likedTimes = redisTemplate.opsForSet().size(key);
            if (likedTimes != null){
                replyVO.setLikedTimes(likedTimes.intValue());
            }
            replyVOS.add(replyVO);
            replyVOS.add(replyVO);
        }
        // 返回结果
        return PageDTO.of(page, replyVOS);
    }

    @Override
    public boolean updateReplyHiddenById(Long id, Boolean hidden) {
        InteractionReply reply = getById(id);
        if (reply == null){
            throw new BadRequestException("问题不存在");
        }
        reply.setHidden(hidden);
        return updateById(reply);
    }
}
