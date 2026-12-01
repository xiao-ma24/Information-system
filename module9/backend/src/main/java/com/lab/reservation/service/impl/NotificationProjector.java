package com.lab.reservation.service.impl;

import com.lab.reservation.common.BusinessTime;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.reservation.entity.*;
import com.lab.reservation.mapper.*;
import com.lab.reservation.service.NotificationSseService;
import com.lab.reservation.service.NotificationWsService;
import com.lab.reservation.vo.NotificationVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationProjector {

    private final NotificationMapper notificationMapper;
    private final NotificationSubscriptionMapper notificationSubscriptionMapper;
    private final ReservationMapper reservationMapper;
    private final EquipmentMapper equipmentMapper;
    private final LabMapper labMapper;
    private final NotificationSseService notificationSseService;
    private final NotificationWsService notificationWsService;

    @Async("notificationExecutor")
    public void project(OrderEvent event) {
        try {
            doProject(event);
        } catch (Exception e) {
            log.error("Failed to project notification for event id={}, action={}: {}",
                    event != null ? event.getId() : null,
                    event != null ? event.getAction() : null,
                    e.getMessage(), e);
        }
    }

    void doProject(OrderEvent event) {
        if (event == null || event.getId() == null || event.getReservationId() == null) {
            return;
        }

        String action = normalizeAction(event.getAction());
        if (action == null || action.isEmpty()) {
            return;
        }

        Reservation reservation = reservationMapper.selectById(event.getReservationId());
        boolean teachingChange = reservation != null && "teaching".equals(reservation.getSourceType())
                && ("reschedule-approve".equals(action) || "cancel".equals(action));
        Set<Long> recipients = teachingChange && event.getUserId() != null
                ? Collections.singleton(event.getUserId()) : resolveRecipients(event.getUserId(), action);

        if (recipients.isEmpty()) {
            return;
        }

        String equipmentName = resolveEquipmentName(reservation);
        String type = mapActionToType(action);
        LocalDateTime createdAt = event.getTimestamp() != null ? event.getTimestamp() : BusinessTime.now();
        String operatorName = event.getOperator() != null ? event.getOperator() : "未知用户";

        for (Long recipientId : recipients) {
            boolean isOwner = recipientId.equals(event.getUserId());
            String title = buildTitle(action, isOwner, operatorName);
            String content = buildContent(action, equipmentName, event.getComment(), isOwner, operatorName);

            if (teachingChange) {
                boolean cancelled = "cancel".equals(action);
                title = cancelled ? "实验课已停课" : "实验课调课已通过";
                content = cancelled ? "《" + reservation.getCourseName() + "》第" + reservation.getWeekNo()
                        + "周已停课。原因：" + event.getComment() : event.getComment();
            }
            Notification notification = new Notification();
            notification.setEventId(event.getId());
            notification.setUserId(recipientId);
            notification.setReservationId(event.getReservationId());
            notification.setType(type);
            notification.setTitle(truncate(title, 100));
            notification.setContent(truncate(content, 500));
            notification.setCreatedAt(createdAt);
            notification.setReadAt(null);
            try {
                notificationMapper.insert(notification);
                notificationSseService.push(recipientId);
                notificationWsService.push(recipientId, toVO(notification));
            } catch (DuplicateKeyException ignored) {
                // uk_notification_event_user enforces idempotency for repeated projection.
            }
        }
    }

    private Set<Long> resolveRecipients(Long ownerId, String action) {
        if (ownerId == null) {
            return Collections.emptySet();
        }

        Set<Long> recipients = new LinkedHashSet<>();
        LambdaQueryWrapper<NotificationSubscription> subQuery = new LambdaQueryWrapper<NotificationSubscription>()
                .eq(NotificationSubscription::getUserId, ownerId)
                .eq(NotificationSubscription::getEventType, action);

        List<NotificationSubscription> subscriptions = notificationSubscriptionMapper.selectList(subQuery);
        NotificationSubscription ownerSub = subscriptions.stream()
                .filter(sub -> ownerId.equals(sub.getUserId()))
                .findFirst()
                .orElse(null);
        if (ownerSub == null || Boolean.TRUE.equals(ownerSub.getEnabled())) {
            recipients.add(ownerId);
        }

        return recipients;
    }

    private String resolveEquipmentName(Reservation reservation) {
        if(reservation==null) return "";
        if(reservation.getLabId()!=null) {
            Lab lab=labMapper.selectById(reservation.getLabId());
            if(lab!=null) return lab.getName();
        }
        if(reservation.getEquipmentId()==null) return "";
        Equipment equipment = equipmentMapper.selectById(reservation.getEquipmentId());
        return equipment != null ? equipment.getName() : "";
    }

    private String normalizeAction(String action) {
        if (action == null) {
            return null;
        }
        String normalized = action.trim();
        if ("auto-check-in".equals(normalized)) {
            return "check-in";
        }
        if ("auto-check-out".equals(normalized)) {
            return "check-out";
        }
        return normalized;
    }

    private String mapActionToType(String action) {
        if(action!=null && action.startsWith("reschedule-"))return "review";
        if (action == null) {
            return "system";
        }
        switch (action) {
            case "submit":
            case "cancel":
                return "reservation";
            case "approve":
            case "reject":
            case "modify":
                return "review";
            case "check-in":
            case "check-out":
                return "usage";
            case "lock":
            case "unlock":
            default:
                return "system";
        }
    }

    private String buildTitle(String action, boolean isOwner, String operatorName) {
        if(action!=null && action.startsWith("reschedule-")) return switch(action) {
            case "reschedule-request" -> "改期申请已提交";
            case "reschedule-approve" -> "改期申请已通过";
            case "reschedule-reject" -> "改期申请已驳回";
            case "reschedule-withdraw" -> "改期申请已撤回";
            default -> "改期状态更新";
        };
        if (action == null) {
            return "系统通知";
        }
        if (isOwner) {
            switch (action) {
                case "submit":
                    return "预约已提交";
                case "approve":
                    return "预约已通过";
                case "reject":
                    return "预约被拒绝";
                case "cancel":
                    return "预约已取消";
                case "check-in":
                    return "设备已签到";
                case "check-out":
                    return "设备已归还";
                case "lock":
                    return "设备已锁定";
                case "unlock":
                    return "设备已解锁";
                case "modify":
                    return "预约已修改";
                default:
                    return "预约状态更新";
            }
        }
        switch (action) {
            case "submit":
                return operatorName + " 提交了预约";
            case "approve":
                return operatorName + " 通过了预约";
            case "reject":
                return operatorName + " 拒绝了预约";
            case "cancel":
                return operatorName + " 取消了预约";
            case "check-in":
                return operatorName + " 已签到";
            case "check-out":
                return operatorName + " 已归还设备";
            case "lock":
                return "设备已锁定";
            case "unlock":
                return "设备已解锁";
            case "modify":
                return operatorName + " 修改了预约";
            default:
                return "预约状态更新";
        }
    }

    private String buildContent(String action, String equipName, String comment, boolean isOwner, String operatorName) {
        if(action!=null && action.startsWith("reschedule-")) return "「"+equipName+"」"+buildTitle(action,isOwner,operatorName)
            +(comment==null?"":"："+comment);
        String base;
        if (action == null) {
            base = "系统通知";
        } else if (isOwner) {
            switch (action) {
                case "submit":
                    base = "您提交了「" + equipName + "」的预约申请";
                    break;
                case "approve":
                    base = "您预约的「" + equipName + "」已通过审核";
                    break;
                case "reject":
                    base = "您预约的「" + equipName + "」被拒绝";
                    break;
                case "cancel":
                    base = "您已取消「" + equipName + "」的预约";
                    break;
                case "check-in":
                    base = "您已签到使用「" + equipName + "」";
                    break;
                case "check-out":
                    base = "您已归还「" + equipName + "」";
                    break;
                case "lock":
                    base = "「" + equipName + "」已被锁定";
                    break;
                case "unlock":
                    base = "「" + equipName + "」已被解锁";
                    break;
                case "modify":
                    base = "「" + equipName + "」的预约已被修改";
                    break;
                default:
                    base = "「" + equipName + "」预约状态已更新";
                    break;
            }
        } else {
            switch (action) {
                case "submit":
                    base = operatorName + " 提交了「" + equipName + "」的预约申请";
                    break;
                case "approve":
                    base = operatorName + " 通过了「" + equipName + "」的预约审核";
                    break;
                case "reject":
                    base = operatorName + " 拒绝了「" + equipName + "」的预约";
                    break;
                case "cancel":
                    base = operatorName + " 取消了「" + equipName + "」的预约";
                    break;
                case "check-in":
                    base = operatorName + " 已签到使用「" + equipName + "」";
                    break;
                case "check-out":
                    base = operatorName + " 已归还「" + equipName + "」";
                    break;
                case "lock":
                    base = "「" + equipName + "」已被锁定";
                    break;
                case "unlock":
                    base = "「" + equipName + "」已被解锁";
                    break;
                case "modify":
                    base = "「" + equipName + "」的预约已被修改";
                    break;
                default:
                    base = "「" + equipName + "」预约状态已更新";
                    break;
            }
        }
        if (comment != null && !comment.isEmpty()) {
            base += "。备注: " + comment;
        }
        return base;
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength - 3) + "...";
    }

    private NotificationVO toVO(Notification notification) {
        NotificationVO vo = new NotificationVO();
        vo.setId(notification.getId());
        vo.setTitle(notification.getTitle());
        vo.setContent(notification.getContent());
        vo.setType(notification.getType());
        vo.setRead(notification.getReadAt() != null);
        vo.setReservationId(notification.getReservationId());
        vo.setCreatedAt(notification.getCreatedAt());
        return vo;
    }
}
