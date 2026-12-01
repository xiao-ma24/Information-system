package com.lab.reservation.service.maintenance;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.*;
import com.lab.reservation.dto.maintenance.FaultDTO;
import com.lab.reservation.entity.*;
import com.lab.reservation.entity.maintenance.FaultActionLog;
import com.lab.reservation.entity.maintenance.FaultReport;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.LabMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.mapper.maintenance.FaultActionLogMapper;
import com.lab.reservation.mapper.maintenance.FaultReportMapper;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.service.EquipmentStateService;
import com.lab.reservation.service.VenueService;
import com.lab.reservation.vo.maintenance.FaultLogVO;
import com.lab.reservation.vo.maintenance.FaultVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 报修与维修验收流程。
 *
 * reported -> triaged -> repairing -> awaiting_acceptance -> closed
 * 验收失败进入 repairing，可再次维修与验收。
 */
@Service
@RequiredArgsConstructor
public class FaultService {

    private static final String REPORTED = "reported";
    private static final String TRIAGED = "triaged";
    private static final String REPAIRING = "repairing";
    private static final String AWAITING = "awaiting_acceptance";
    private static final String CLOSED = "closed";
    private static final Set<String> SEVERITIES = Set.of("low", "medium", "high");
    private static final Set<String> RESTORABLE = Set.of("maintenance", "locked");

    private final FaultReportMapper faults;
    private final FaultActionLogMapper faultLogs;
    private final EquipmentMapper equipmentMapper;
    private final LabMapper labMapper;
    private final UserMapper userMapper;
    private final EquipmentStateService states;
    private final VenueService venues;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.lab.reservation.mapper.NotificationMapper notificationMapper;

    @Transactional
    public FaultVO submit(FaultDTO.Submit dto) {
        Equipment equipment = requireEquipment(dto.getEquipmentId());
        Long operator = SecurityUtil.getCurrentUserId();
        FaultReport fault = new FaultReport();
        fault.setEquipmentId(equipment.getId());
        fault.setReporterId(operator);
        fault.setDescription(dto.getDescription().trim());
        fault.setStatus(REPORTED);
        if (managesLab(equipment.getLabId())) {
            if ("scrapped".equals(equipment.getStatus())) throw MaintenanceErrors.flowInvalid();
            if (!"maintenance".equals(equipment.getStatus())) {
                EquipmentStateRecord record = states.transition(equipment.getId(), "maintenance",
                        truncate("报修：" + dto.getDescription(), 500));
                fault.setStateRecordId(record.getId());
            }
        }
        faults.insert(fault);
        appendLog(fault.getId(), "submit", null, REPORTED, dto.getDescription().trim(), operator);
        notifyAdminsOnFault(fault, equipment);
        return toVOs(List.of(fault)).get(0);
    }

    private void notifyAdminsOnFault(FaultReport fault, Equipment equipment) {
        if (notificationMapper == null || fault.getId() == null) return;
        try {
            List<User> admins = userMapper.selectList(new LambdaQueryWrapper<User>()
                    .eq(User::getRole, "admin").eq(User::getStatus, "active"));
            long syntheticEventId = 900000L + fault.getId();
            for (User admin : admins) {
                Notification n = new Notification();
                n.setEventId(syntheticEventId);
                n.setUserId(admin.getId());
                n.setReservationId(0L);
                n.setType("fault");
                n.setTitle("新增设备故障报修：" + equipment.getName());
                n.setContent("设备「" + equipment.getName() + "」收到新的故障报修单：" + truncate(fault.getDescription(), 200));
                notificationMapper.insert(n);
            }
        } catch (Exception ignored) {
        }
    }

    public PageResult<FaultVO> list(String status, Long equipmentId, int page, int size) {
        LambdaQueryWrapper<FaultReport> query = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) query.eq(FaultReport::getStatus, status);
        if (equipmentId != null) query.eq(FaultReport::getEquipmentId, equipmentId);
        applyScope(query);
        query.orderByDesc(FaultReport::getCreatedAt).orderByDesc(FaultReport::getId);
        Page<FaultReport> result = faults.selectPage(new Page<>(page, size), query);
        return new PageResult<>(toVOs(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize(), result.getPages());
    }

    public FaultVO detail(Long id) {
        FaultReport fault = requireFault(id);
        assertCanView(fault);
        return toVOs(List.of(fault)).get(0);
    }

    public List<FaultLogVO> logs(Long id) {
        FaultReport fault = requireFault(id);
        assertCanView(fault);
        List<FaultActionLog> rows = faultLogs.selectList(new LambdaQueryWrapper<FaultActionLog>()
                .eq(FaultActionLog::getFaultId, id).orderByAsc(FaultActionLog::getId));
        Set<Long> userIds = rows.stream().map(FaultActionLog::getOperatorId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> names = userNames(userIds);
        return rows.stream().map(row -> {
            FaultLogVO vo = new FaultLogVO();
            vo.setId(row.getId());
            vo.setFaultId(row.getFaultId());
            vo.setAction(row.getAction());
            vo.setFromStatus(row.getFromStatus());
            vo.setToStatus(row.getToStatus());
            vo.setNote(row.getNote());
            vo.setOperatorId(row.getOperatorId());
            vo.setOperatorName(names.get(row.getOperatorId()));
            vo.setCreatedAt(row.getCreatedAt());
            return vo;
        }).collect(Collectors.toList());
    }

    @Transactional
    public FaultVO triage(Long id, FaultDTO.Triage dto) {
        FaultReport fault = lockFault(id);
        Equipment equipment = requireEquipment(fault.getEquipmentId());
        requireManager(equipment);
        if (!REPORTED.equals(fault.getStatus()) || !SEVERITIES.contains(dto.getSeverity()))
            throw MaintenanceErrors.flowInvalid();
        if ("scrapped".equals(equipment.getStatus())) throw MaintenanceErrors.flowInvalid();
        if (!"maintenance".equals(equipment.getStatus())) {
            EquipmentStateRecord record = states.transition(equipment.getId(), "maintenance", "受理报修");
            fault.setStateRecordId(record.getId());
        }
        fault.setSeverity(dto.getSeverity());
        fault.setStatus(TRIAGED);
        fault.setHandlerId(SecurityUtil.getCurrentUserId());
        fault.setHandledAt(BusinessTime.now());
        faults.updateById(fault);
        appendLog(id, "triaged", REPORTED, TRIAGED, "严重程度：" + dto.getSeverity(),
                SecurityUtil.getCurrentUserId());
        return toVOs(List.of(fault)).get(0);
    }

    @Transactional
    public FaultVO startRepair(Long id, FaultDTO.Repair dto) {
        FaultReport fault = lockFault(id);
        Equipment equipment = requireEquipment(fault.getEquipmentId());
        requireManager(equipment);
        if (!TRIAGED.equals(fault.getStatus())) throw MaintenanceErrors.flowInvalid();
        fault.setVendor(dto.getVendor().trim());
        fault.setStatus(REPAIRING);
        fault.setHandlerId(SecurityUtil.getCurrentUserId());
        fault.setHandledAt(BusinessTime.now());
        faults.updateById(fault);
        appendLog(id, "start-repair", TRIAGED, REPAIRING, "送修厂商：" + dto.getVendor().trim(),
                SecurityUtil.getCurrentUserId());
        return toVOs(List.of(fault)).get(0);
    }

    @Transactional
    public FaultVO completeRepair(Long id, FaultDTO.Complete dto) {
        FaultReport fault = lockFault(id);
        Equipment equipment = requireEquipment(fault.getEquipmentId());
        requireManager(equipment);
        if (!REPAIRING.equals(fault.getStatus())) throw MaintenanceErrors.flowInvalid();
        fault.setRepairNote(dto.getRepairNote().trim());
        fault.setStatus(AWAITING);
        fault.setHandlerId(SecurityUtil.getCurrentUserId());
        fault.setHandledAt(BusinessTime.now());
        faults.updateById(fault);
        appendLog(id, "complete-repair", REPAIRING, AWAITING, dto.getRepairNote().trim(),
                SecurityUtil.getCurrentUserId());
        return toVOs(List.of(fault)).get(0);
    }

    @Transactional
    public FaultVO accept(Long id, FaultDTO.Accept dto) {
        FaultReport snapshot = requireFault(id);
        List<FaultReport> siblings = faults.selectList(new LambdaQueryWrapper<FaultReport>()
                .eq(FaultReport::getEquipmentId, snapshot.getEquipmentId())
                .orderByAsc(FaultReport::getId).last("FOR UPDATE"));
        FaultReport fault = siblings.stream().filter(row -> Objects.equals(row.getId(), id))
                .findFirst().orElseThrow(MaintenanceErrors::faultNotFound);
        Equipment equipment = requireEquipment(fault.getEquipmentId());
        requireManager(equipment);
        if (!AWAITING.equals(fault.getStatus())) throw MaintenanceErrors.flowInvalid();
        if (dto.getNote() == null || dto.getNote().isBlank())
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        Long operator = SecurityUtil.getCurrentUserId();
        String note = dto.getNote().trim();
        if (Boolean.TRUE.equals(dto.getSuccess())) {
            fault.setAcceptanceNote(note);
            fault.setStatus(CLOSED);
            fault.setHandlerId(operator);
            fault.setHandledAt(BusinessTime.now());
            faults.updateById(fault);
            appendLog(id, "closed", AWAITING, CLOSED, note, operator);
            if (fault.getClosureId() != null) venues.cancelClosure(fault.getClosureId());
            boolean unresolved = siblings.stream()
                    .anyMatch(row -> !Objects.equals(row.getId(), id) && !CLOSED.equals(row.getStatus()));
            if (!unresolved && !"scrapped".equals(equipment.getStatus())
                    && RESTORABLE.contains(equipment.getStatus())) {
                states.transition(equipment.getId(), "available", "报修验收通过，恢复设备可用");
            }
        } else {
            fault.setStatus(REPAIRING);
            fault.setHandlerId(operator);
            fault.setHandledAt(BusinessTime.now());
            faults.updateById(fault);
            appendLog(id, "accept-failed", AWAITING, REPAIRING, note, operator);
        }
        return toVOs(List.of(fault)).get(0);
    }

    /** 为当前报修创建场地封闭，并只把返回的封闭ID关联到本条报修。 */
    @Transactional
    public FaultVO createClosure(Long id, FaultDTO.Closure dto) {
        FaultReport fault = lockFault(id);
        Equipment equipment = requireEquipment(fault.getEquipmentId());
        requireManager(equipment);
        if (CLOSED.equals(fault.getStatus()) || fault.getClosureId() != null)
            throw MaintenanceErrors.flowInvalid();
        LabClosure closure = venues.createClosure(equipment.getLabId(),
                dto.getStartAt(), dto.getEndAt(), dto.getReason().trim());
        fault.setClosureId(closure.getId());
        faults.updateById(fault);
        appendLog(id, "closure-created", fault.getStatus(), fault.getStatus(),
                "关联封闭ID：" + closure.getId(), SecurityUtil.getCurrentUserId());
        return toVOs(List.of(fault)).get(0);
    }

    private FaultReport requireFault(Long id) {
        FaultReport fault = faults.selectById(id);
        if (fault == null) throw MaintenanceErrors.faultNotFound();
        return fault;
    }

    private FaultReport lockFault(Long id) {
        FaultReport fault = faults.selectOne(new LambdaQueryWrapper<FaultReport>()
                .eq(FaultReport::getId, id).last("FOR UPDATE"));
        if (fault == null) throw MaintenanceErrors.faultNotFound();
        return fault;
    }

    private Equipment requireEquipment(Long id) {
        Equipment equipment = equipmentMapper.selectById(id);
        if (equipment == null) throw new BusinessException(ErrorCode.EQUIPMENT_NOT_FOUND);
        return equipment;
    }

    private boolean isAdmin() {
        return "admin".equals(SecurityUtil.getCurrentRole());
    }

    /** 管理员或设备所属实验室负责人。 */
    private boolean managesLab(Long labId) {
        if (isAdmin()) return true;
        if (!"teacher".equals(SecurityUtil.getCurrentRole())) return false;
        Lab lab = labMapper.selectById(labId);
        return lab != null && Objects.equals(lab.getManagerId(), SecurityUtil.getCurrentUserId());
    }

    private void requireManager(Equipment equipment) {
        if (!managesLab(equipment.getLabId())) throw new BusinessException(ErrorCode.FORBIDDEN);
    }

    private void assertCanView(FaultReport fault) {
        if (isAdmin()) return;
        if (Objects.equals(fault.getReporterId(), SecurityUtil.getCurrentUserId())) return;
        throw new BusinessException(ErrorCode.FORBIDDEN);
    }

    private void applyScope(LambdaQueryWrapper<FaultReport> query) {
        if (isAdmin()) return;
        Long operator = SecurityUtil.getCurrentUserId();
        query.eq(FaultReport::getReporterId, operator);
    }

    private void appendLog(Long faultId, String action, String from, String to, String note, Long operator) {
        FaultActionLog log = new FaultActionLog();
        log.setFaultId(faultId);
        log.setAction(action);
        log.setFromStatus(from);
        log.setToStatus(to);
        log.setNote(truncate(note, 500));
        log.setOperatorId(operator);
        faultLogs.insert(log);
    }

    private static String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }

    private List<FaultVO> toVOs(List<FaultReport> rows) {
        if (rows.isEmpty()) return List.of();
        List<Long> equipmentIds = rows.stream().map(FaultReport::getEquipmentId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        Map<Long, Equipment> equipmentById = equipmentIds.isEmpty() ? Map.of()
                : equipmentMapper.selectBatchIds(equipmentIds).stream()
                .collect(Collectors.toMap(Equipment::getId, row -> row));
        List<Long> labIds = equipmentById.values().stream().map(Equipment::getLabId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        Map<Long, Lab> labById = labIds.isEmpty() ? Map.of()
                : labMapper.selectBatchIds(labIds).stream()
                .collect(Collectors.toMap(Lab::getId, row -> row));
        Set<Long> userIds = new HashSet<>();
        rows.forEach(row -> {
            if (row.getReporterId() != null) userIds.add(row.getReporterId());
            if (row.getHandlerId() != null) userIds.add(row.getHandlerId());
        });
        Map<Long, String> names = userNames(userIds);
        return rows.stream().map(row -> {
            FaultVO vo = new FaultVO();
            vo.setId(row.getId());
            vo.setEquipmentId(row.getEquipmentId());
            Equipment equipment = equipmentById.get(row.getEquipmentId());
            if (equipment != null) {
                vo.setEquipmentName(equipment.getName());
                vo.setLabId(equipment.getLabId());
                Lab lab = labById.get(equipment.getLabId());
                if (lab != null) {
                    vo.setLabName(lab.getName());
                    vo.setLabLocation(lab.getLocation());
                }
            }
            vo.setReporterId(row.getReporterId());
            vo.setReporterName(names.get(row.getReporterId()));
            vo.setDescription(row.getDescription());
            vo.setSeverity(row.getSeverity());
            vo.setStatus(row.getStatus());
            vo.setVendor(row.getVendor());
            vo.setRepairNote(row.getRepairNote());
            vo.setAcceptanceNote(row.getAcceptanceNote());
            vo.setClosureId(row.getClosureId());
            vo.setStateRecordId(row.getStateRecordId());
            vo.setHandlerId(row.getHandlerId());
            vo.setHandlerName(names.get(row.getHandlerId()));
            vo.setHandledAt(row.getHandledAt());
            vo.setCreatedAt(row.getCreatedAt());
            vo.setUpdatedAt(row.getUpdatedAt());
            return vo;
        }).collect(Collectors.toList());
    }

    private Map<Long, String> userNames(Set<Long> ids) {
        Set<Long> clean = ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (clean.isEmpty()) return Map.of();
        return userMapper.selectBatchIds(clean).stream()
                .collect(Collectors.toMap(User::getId, User::getRealName));
    }
}
