package com.lab.reservation.service.rental;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.ReservationRules;
import com.lab.reservation.dto.RescheduleDTO;
import com.lab.reservation.dto.ReservationDTO;
import com.lab.reservation.dto.UsageDTO;
import com.lab.reservation.dto.rental.RentalDTO;
import com.lab.reservation.entity.Equipment;
import com.lab.reservation.entity.Lab;
import com.lab.reservation.entity.Reservation;
import com.lab.reservation.entity.User;
import com.lab.reservation.entity.rental.ExternalRental;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.LabMapper;
import com.lab.reservation.mapper.ReservationMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.mapper.rental.ExternalRentalMapper;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.service.RescheduleService;
import com.lab.reservation.service.ReservationService;
import com.lab.reservation.service.UsageService;
import com.lab.reservation.util.ConvertUtil;
import com.lab.reservation.vo.ReservationVO;
import com.lab.reservation.vo.rental.RentalVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 校外租借业务；预约、审批、改期、使用记录全部复用共享服务。 */
@Service
@RequiredArgsConstructor
public class RentalServiceImpl implements RentalService {

    private static final String SUBMITTED = "submitted";
    private static final String HANDED_OVER = "handed_over";
    private static final String RETURNED = "returned";
    private static final String CANCELLED = "cancelled";
    private static final String UNPAID = "unpaid";
    private static final String PAID = "paid";
    private static final String REFUNDED = "refunded";

    private final ExternalRentalMapper rentals;
    private final ReservationMapper reservations;
    private final UserMapper users;
    private final LabMapper labs;
    private final EquipmentMapper equipment;
    private final ReservationService reservationService;
    private final UsageService usageService;
    private final RescheduleService rescheduleService;

    @Override
    @Transactional
    public RentalVO create(RentalDTO.Create request) {
        requireAdmin();
        validateContract(request);
        assertUniqueContract(request.getContractNo(), null);

        Long operatorId = SecurityUtil.getCurrentUserId();
        ReservationVO created = reservationService.createReservation(operatorId, toReservationRequest(request));

        ExternalRental rental = new ExternalRental();
        rental.setReservationId(created.getId());
        rental.setExternalOrg(trim(request.getExternalOrg()));
        rental.setContactName(trim(request.getContactName()));
        rental.setContactPhone(trim(request.getContactPhone()));
        rental.setContractNo(trim(request.getContractNo()));
        rental.setAmount(request.getAmount());
        rental.setPaymentStatus(UNPAID);
        rental.setIncomeNo("SF" + LocalDate.now().getYear() + String.format("%04d", System.currentTimeMillis() % 10000));
        rental.setIncomeItem("实验室校外租借费");
        rental.setPayerId("ORG-" + Math.abs(trim(request.getExternalOrg()).hashCode() % 100000));
        rental.setFinanceAuditStatus("待审");
        rental.setStatus(SUBMITTED);
        rental.setCreatedBy(operatorId);
        try {
            rentals.insert(rental);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(RentalErrors.NUMBER_DUPLICATED, RentalErrors.MSG_NUMBER_DUPLICATED);
        }
        return assemble(rental);
    }

    @Override
    public PageResult<RentalVO> list(RentalDTO.Query query) {
        requireAdmin();
        int page = Math.max(query.getPage(), 1);
        int size = Math.min(Math.max(query.getSize(), 1), 100);
        LambdaQueryWrapper<ExternalRental> wrapper = new LambdaQueryWrapper<>();
        if (notBlank(query.getPaymentStatus())) {
            if (!List.of(UNPAID, PAID, REFUNDED).contains(query.getPaymentStatus())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST);
            }
            wrapper.eq(ExternalRental::getPaymentStatus, query.getPaymentStatus());
        }
        if (notBlank(query.getStatus())) {
            if (!List.of(SUBMITTED, HANDED_OVER, RETURNED, CANCELLED).contains(query.getStatus())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST);
            }
            wrapper.eq(ExternalRental::getStatus, query.getStatus());
        }
        if (notBlank(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ExternalRental::getExternalOrg, keyword)
                    .or().like(ExternalRental::getContractNo, keyword));
        }
        if (notBlank(query.getDate())) {
            LocalDate day = ReservationRules.date(query.getDate());
            wrapper.apply("reservation_id IN (SELECT id FROM reservation WHERE date = {0})", day);
        }
        wrapper.orderByDesc(ExternalRental::getCreatedAt);

        Page<ExternalRental> result = rentals.selectPage(new Page<>(page, size), wrapper);
        return new PageResult<>(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize(), result.getPages());
    }

    @Override
    public RentalVO detail(Long id) {
        requireAdmin();
        ExternalRental rental = rentals.selectById(id);
        if (rental == null) {
            throw new BusinessException(RentalErrors.NOT_FOUND, RentalErrors.MSG_NOT_FOUND);
        }
        return assemble(rental);
    }

    @Override
    @Transactional
    public RentalVO updatePayment(Long id, RentalDTO.Payment request) {
        requireAdmin();
        ExternalRental rental = lock(id);
        String target = request.getPaymentStatus();
        String current = rental.getPaymentStatus();
        if (PAID.equals(target)) {
            if (CANCELLED.equals(rental.getStatus())) {
                throw new BusinessException(RentalErrors.STATUS_NOT_ALLOWED, RentalErrors.MSG_STATUS_NOT_ALLOWED);
            }
            Reservation root = reservations.selectById(rental.getReservationId());
            if (root != null && List.of("rejected", "cancelled").contains(root.getStatus())) {
                throw new BusinessException(RentalErrors.STATUS_NOT_ALLOWED, RentalErrors.MSG_STATUS_NOT_ALLOWED);
            }
        }
        boolean allowed = (PAID.equals(target) && UNPAID.equals(current))
                || (REFUNDED.equals(target) && PAID.equals(current));
        if (!allowed) {
            throw new BusinessException(RentalErrors.PAYMENT_NOT_ALLOWED, RentalErrors.MSG_PAYMENT_NOT_ALLOWED);
        }
        String finAudit = PAID.equals(target) ? "已审" : "退回";
        BigDecimal recAmount = PAID.equals(target) ? rental.getAmount() : BigDecimal.ZERO;
        LocalDate incDate = PAID.equals(target) ? LocalDate.now() : rental.getIncomeDate();
        String voucher = request.getVoucherNo() != null && !request.getVoucherNo().isBlank()
                ? request.getVoucherNo().trim() : rental.getVoucherNo();
        String subject = request.getSubjectCode() != null && !request.getSubjectCode().isBlank()
                ? request.getSubjectCode().trim()
                : (PAID.equals(target) && (rental.getSubjectCode() == null || rental.getSubjectCode().isBlank()) ? "400105" : rental.getSubjectCode());
        int changed = rentals.update(null, new LambdaUpdateWrapper<ExternalRental>()
                .eq(ExternalRental::getId, id)
                .eq(ExternalRental::getPaymentStatus, current)
                .set(ExternalRental::getPaymentStatus, target)
                .set(ExternalRental::getPaymentRemark, request.getRemark())
                .set(ExternalRental::getFinanceAuditStatus, finAudit)
                .set(ExternalRental::getReceivedAmount, recAmount)
                .set(ExternalRental::getIncomeDate, incDate)
                .set(ExternalRental::getVoucherNo, voucher)
                .set(ExternalRental::getSubjectCode, subject));
        if (changed != 1) {
            throw new BusinessException(RentalErrors.PAYMENT_NOT_ALLOWED, RentalErrors.MSG_PAYMENT_NOT_ALLOWED);
        }
        rental.setPaymentStatus(target);
        rental.setPaymentRemark(request.getRemark());
        rental.setFinanceAuditStatus(finAudit);
        rental.setReceivedAmount(recAmount);
        rental.setIncomeDate(incDate);
        rental.setVoucherNo(voucher);
        rental.setSubjectCode(subject);
        return assemble(rental);
    }

    @Override
    @Transactional
    public RentalVO handover(Long id, RentalDTO.Handover request) {
        requireAdmin();
        ExternalRental rental = lock(id);
        if (!SUBMITTED.equals(rental.getStatus())) {
            throw new BusinessException(RentalErrors.STATUS_NOT_ALLOWED, RentalErrors.MSG_STATUS_NOT_ALLOWED);
        }
        if (!PAID.equals(rental.getPaymentStatus())) {
            throw new BusinessException(RentalErrors.PAYMENT_NOT_ALLOWED, RentalErrors.MSG_PAYMENT_NOT_ALLOWED);
        }
        String handoverNo = requireNumber(request.getHandoverNo());
        assertUniqueHandover(handoverNo, id);
        Reservation reservation = reservations.selectById(rental.getReservationId());
        if (reservation == null || !"approved".equals(reservation.getStatus())) {
            throw new BusinessException(RentalErrors.STATUS_NOT_ALLOWED, RentalErrors.MSG_STATUS_NOT_ALLOWED);
        }

        UsageDTO.ActionRequest action = new UsageDTO.ActionRequest();
        action.setReservationId(reservation.getId());
        action.setAction("check-in");
        action.setRemark("校外租借交接 " + handoverNo);
        usageService.submitAction(SecurityUtil.getCurrentUserId(), action);

        try {
            int changed = rentals.update(null, new LambdaUpdateWrapper<ExternalRental>()
                    .eq(ExternalRental::getId, id)
                    .eq(ExternalRental::getStatus, SUBMITTED)
                    .set(ExternalRental::getStatus, HANDED_OVER)
                    .set(ExternalRental::getHandoverNo, handoverNo));
            if (changed != 1) {
                throw new BusinessException(RentalErrors.STATUS_NOT_ALLOWED, RentalErrors.MSG_STATUS_NOT_ALLOWED);
            }
        } catch (DuplicateKeyException e) {
            throw new BusinessException(RentalErrors.NUMBER_DUPLICATED, RentalErrors.MSG_NUMBER_DUPLICATED);
        }
        rental.setStatus(HANDED_OVER);
        rental.setHandoverNo(handoverNo);
        return assemble(rental);
    }

    @Override
    @Transactional
    public RentalVO returnRental(Long id, RentalDTO.Return request) {
        requireAdmin();
        ExternalRental rental = lock(id);
        if (!HANDED_OVER.equals(rental.getStatus())) {
            throw new BusinessException(RentalErrors.STATUS_NOT_ALLOWED, RentalErrors.MSG_STATUS_NOT_ALLOWED);
        }
        String returnNo = requireNumber(request.getReturnNo());
        String issueNo = notBlank(request.getIssueNo()) ? trim(request.getIssueNo()) : null;
        if (issueNo != null && issueNo.length() > 50) {
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }
        assertUniqueReturn(returnNo, id);
        assertUniqueIssue(issueNo, id);
        Reservation reservation = reservations.selectById(rental.getReservationId());
        if (reservation == null) {
            throw new BusinessException(RentalErrors.STATUS_NOT_ALLOWED, RentalErrors.MSG_STATUS_NOT_ALLOWED);
        }

        UsageDTO.ActionRequest action = new UsageDTO.ActionRequest();
        action.setReservationId(reservation.getId());
        action.setAction("check-out");
        action.setRemark(issueNo == null ? "校外租借归还 " + returnNo : "校外租借归还 " + returnNo + "，问题单 " + issueNo);
        usageService.submitAction(SecurityUtil.getCurrentUserId(), action);

        try {
            int changed = rentals.update(null, new LambdaUpdateWrapper<ExternalRental>()
                    .eq(ExternalRental::getId, id)
                    .eq(ExternalRental::getStatus, HANDED_OVER)
                    .set(ExternalRental::getStatus, RETURNED)
                    .set(ExternalRental::getReturnNo, returnNo)
                    .set(ExternalRental::getIssueNo, issueNo));
            if (changed != 1) {
                throw new BusinessException(RentalErrors.STATUS_NOT_ALLOWED, RentalErrors.MSG_STATUS_NOT_ALLOWED);
            }
        } catch (DuplicateKeyException e) {
            throw new BusinessException(RentalErrors.NUMBER_DUPLICATED, RentalErrors.MSG_NUMBER_DUPLICATED);
        }
        rental.setStatus(RETURNED);
        rental.setReturnNo(returnNo);
        rental.setIssueNo(issueNo);
        return assemble(rental);
    }

    @Override
    @Transactional
    public void reschedule(Long id, RescheduleDTO.Create request) {
        requireAdmin();
        ExternalRental rental = lock(id);
        if (!SUBMITTED.equals(rental.getStatus())) {
            throw new BusinessException(RentalErrors.STATUS_NOT_ALLOWED, RentalErrors.MSG_STATUS_NOT_ALLOWED);
        }
        Reservation reservation = reservations.selectById(rental.getReservationId());
        if (reservation == null || !"approved".equals(reservation.getStatus())) {
            throw new BusinessException(RentalErrors.STATUS_NOT_ALLOWED, RentalErrors.MSG_STATUS_NOT_ALLOWED);
        }
        rescheduleService.submit(reservation.getId(), request);
    }

    @Override
    @Transactional
    public void cancel(Long id) {
        requireAdmin();
        ExternalRental rental = lock(id);
        if (!SUBMITTED.equals(rental.getStatus())) {
            throw new BusinessException(RentalErrors.STATUS_NOT_ALLOWED, RentalErrors.MSG_STATUS_NOT_ALLOWED);
        }
        Reservation root = reservations.selectById(rental.getReservationId());
        if (root == null || (!"rejected".equals(root.getStatus()) && !"cancelled".equals(root.getStatus()))) {
            reservationService.cancelReservation(rental.getReservationId(), SecurityUtil.getCurrentUserId());
        }
        int changed = rentals.update(null, new LambdaUpdateWrapper<ExternalRental>()
                .eq(ExternalRental::getId, id)
                .eq(ExternalRental::getStatus, SUBMITTED)
                .set(ExternalRental::getStatus, CANCELLED));
        if (changed != 1) {
            throw new BusinessException(RentalErrors.STATUS_NOT_ALLOWED, RentalErrors.MSG_STATUS_NOT_ALLOWED);
        }
    }

    private ReservationDTO.CreateRequest toReservationRequest(RentalDTO.Create request) {
        ReservationDTO.CreateRequest target = new ReservationDTO.CreateRequest();
        target.setLabId(request.getLabId());
        target.setEquipmentId(request.getEquipmentId());
        target.setSourceType("external");
        target.setDate(request.getDate());
        target.setStartTime(request.getStartTime());
        target.setEndTime(request.getEndTime());
        target.setPurpose(request.getPurpose());
        target.setParticipants(request.getParticipants());
        target.setRemark(request.getRemark());
        return target;
    }

    private void validateContract(RentalDTO.Create request) {
        String org = trim(request.getExternalOrg());
        String name = trim(request.getContactName());
        String phone = trim(request.getContactPhone());
        String contractNo = trim(request.getContractNo());
        BigDecimal amount = request.getAmount();
        boolean invalid = org == null || org.length() > 100
                || name == null || name.length() > 50
                || phone == null || phone.length() > 20
                || contractNo == null || contractNo.length() > 50
                || amount == null || amount.compareTo(BigDecimal.ZERO) < 0
                || amount.stripTrailingZeros().scale() > 2
                || amount.precision() - amount.scale() > 10;
        if (invalid) {
            throw new BusinessException(RentalErrors.CONTRACT_INVALID, RentalErrors.MSG_CONTRACT_INVALID);
        }
    }

    private ExternalRental lock(Long id) {
        ExternalRental rental = rentals.selectOne(new LambdaQueryWrapper<ExternalRental>()
                .eq(ExternalRental::getId, id).last("FOR UPDATE"));
        if (rental == null) {
            throw new BusinessException(RentalErrors.NOT_FOUND, RentalErrors.MSG_NOT_FOUND);
        }
        return rental;
    }

    private void assertUniqueContract(String contractNo, Long excludeId) {
        LambdaQueryWrapper<ExternalRental> wrapper = new LambdaQueryWrapper<ExternalRental>()
                .eq(ExternalRental::getContractNo, trim(contractNo));
        if (excludeId != null) wrapper.ne(ExternalRental::getId, excludeId);
        if (rentals.selectCount(wrapper) > 0) {
            throw new BusinessException(RentalErrors.NUMBER_DUPLICATED, RentalErrors.MSG_NUMBER_DUPLICATED);
        }
    }

    private void assertUniqueHandover(String handoverNo, Long excludeId) {
        LambdaQueryWrapper<ExternalRental> wrapper = new LambdaQueryWrapper<ExternalRental>()
                .eq(ExternalRental::getHandoverNo, handoverNo);
        if (excludeId != null) wrapper.ne(ExternalRental::getId, excludeId);
        if (rentals.selectCount(wrapper) > 0) {
            throw new BusinessException(RentalErrors.NUMBER_DUPLICATED, RentalErrors.MSG_NUMBER_DUPLICATED);
        }
    }

    private void assertUniqueReturn(String returnNo, Long excludeId) {
        LambdaQueryWrapper<ExternalRental> wrapper = new LambdaQueryWrapper<ExternalRental>()
                .eq(ExternalRental::getReturnNo, returnNo);
        if (excludeId != null) wrapper.ne(ExternalRental::getId, excludeId);
        if (rentals.selectCount(wrapper) > 0) {
            throw new BusinessException(RentalErrors.NUMBER_DUPLICATED, RentalErrors.MSG_NUMBER_DUPLICATED);
        }
    }

    private void assertUniqueIssue(String issueNo, Long excludeId) {
        if (issueNo == null) return;
        LambdaQueryWrapper<ExternalRental> wrapper = new LambdaQueryWrapper<ExternalRental>()
                .eq(ExternalRental::getIssueNo, issueNo);
        if (excludeId != null) wrapper.ne(ExternalRental::getId, excludeId);
        if (rentals.selectCount(wrapper) > 0) {
            throw new BusinessException(RentalErrors.NUMBER_DUPLICATED, RentalErrors.MSG_NUMBER_DUPLICATED);
        }
    }

    private String requireNumber(String value) {
        String trimmed = trim(value);
        if (trimmed == null || trimmed.length() > 50) {
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }
        return trimmed;
    }

    private void requireAdmin() {
        if (!"admin".equals(SecurityUtil.getCurrentRole())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    private RentalVO assemble(ExternalRental rental) {
        Reservation reservation = reservationMapperSelect(rental.getReservationId());
        Lab lab = reservation != null && reservation.getLabId() != null
                ? labs.selectById(reservation.getLabId()) : null;
        Equipment target = reservation != null && reservation.getEquipmentId() != null
                ? equipment.selectById(reservation.getEquipmentId()) : null;
        User creator = rental.getCreatedBy() != null ? users.selectById(rental.getCreatedBy()) : null;
        return toVO(rental, reservation, lab, target, creator);
    }

    private Reservation reservationMapperSelect(Long id) {
        return id == null ? null : reservations.selectById(id);
    }

    private List<RentalVO> toVOList(List<ExternalRental> list) {
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> reservationIds = new LinkedHashSet<>();
        Set<Long> creatorIds = new LinkedHashSet<>();
        for (ExternalRental rental : list) {
            if (rental.getReservationId() != null) reservationIds.add(rental.getReservationId());
            if (rental.getCreatedBy() != null) creatorIds.add(rental.getCreatedBy());
        }
        Map<Long, Reservation> reservationMap = reservationIds.isEmpty() ? Collections.emptyMap()
                : reservations.selectBatchIds(reservationIds).stream()
                    .collect(Collectors.toMap(Reservation::getId, Function.identity(), (a, b) -> a));
        Set<Long> labIds = new LinkedHashSet<>();
        Set<Long> equipmentIds = new LinkedHashSet<>();
        for (Reservation reservation : reservationMap.values()) {
            if (reservation.getLabId() != null) labIds.add(reservation.getLabId());
            if (reservation.getEquipmentId() != null) equipmentIds.add(reservation.getEquipmentId());
        }
        Map<Long, Lab> labMap = labIds.isEmpty() ? Collections.emptyMap()
                : labs.selectBatchIds(labIds).stream()
                    .collect(Collectors.toMap(Lab::getId, Function.identity(), (a, b) -> a));
        Map<Long, Equipment> equipmentMap = equipmentIds.isEmpty() ? Collections.emptyMap()
                : equipment.selectBatchIds(equipmentIds).stream()
                    .collect(Collectors.toMap(Equipment::getId, Function.identity(), (a, b) -> a));
        Map<Long, User> userMap = creatorIds.isEmpty() ? Collections.emptyMap()
                : users.selectBatchIds(creatorIds).stream()
                    .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
        return list.stream().map(rental -> {
            Reservation reservation = reservationMap.get(rental.getReservationId());
            Lab lab = reservation == null ? null : labMap.get(reservation.getLabId());
            Equipment target = reservation == null ? null : equipmentMap.get(reservation.getEquipmentId());
            return toVO(rental, reservation, lab, target, userMap.get(rental.getCreatedBy()));
        }).collect(Collectors.toList());
    }

    private RentalVO toVO(ExternalRental rental, Reservation reservation, Lab lab,
                          Equipment target, User creator) {
        RentalVO vo = new RentalVO();
        vo.setId(rental.getId());
        vo.setReservationId(rental.getReservationId());
        vo.setExternalOrg(rental.getExternalOrg());
        vo.setContactName(rental.getContactName());
        vo.setContactPhone(rental.getContactPhone());
        vo.setContractNo(rental.getContractNo());
        vo.setAmount(rental.getAmount());
        vo.setPaymentStatus(rental.getPaymentStatus());
        vo.setPaymentRemark(rental.getPaymentRemark());
        vo.setIncomeNo(rental.getIncomeNo());
        vo.setIncomeItem(rental.getIncomeItem());
        vo.setPayerId(rental.getPayerId());
        vo.setReceivedAmount(rental.getReceivedAmount());
        vo.setIncomeDate(rental.getIncomeDate() != null ? rental.getIncomeDate().toString() : null);
        vo.setFinanceAuditStatus(rental.getFinanceAuditStatus());
        vo.setVoucherNo(rental.getVoucherNo());
        vo.setSubjectCode(rental.getSubjectCode());
        vo.setHandoverNo(rental.getHandoverNo());
        vo.setReturnNo(rental.getReturnNo());
        vo.setIssueNo(rental.getIssueNo());
        vo.setStatus(rental.getStatus());
        vo.setCreatedBy(rental.getCreatedBy());
        vo.setCreatedByName(creator == null ? null : creator.getRealName());
        vo.setCreatedAt(ConvertUtil.formatDateTime(rental.getCreatedAt()));
        vo.setUpdatedAt(ConvertUtil.formatDateTime(rental.getUpdatedAt()));
        if (reservation != null) {
            vo.setReservationStatus(reservation.getStatus());
            vo.setLabId(reservation.getLabId());
            vo.setEquipmentId(reservation.getEquipmentId());
            vo.setDate(reservation.getDate() == null ? null : reservation.getDate().toString());
            vo.setStartTime(reservation.getStartTime());
            vo.setEndTime(reservation.getEndTime());
            vo.setPurpose(reservation.getPurpose());
            vo.setParticipants(reservation.getParticipants());
            vo.setSourceType(reservation.getSourceType());
        }
        if (lab != null) vo.setLabName(lab.getName());
        if (target != null) vo.setEquipmentName(target.getName());
        return vo;
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static String trim(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
