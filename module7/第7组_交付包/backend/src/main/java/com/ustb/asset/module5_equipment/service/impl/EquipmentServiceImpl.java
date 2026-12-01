package com.ustb.asset.module5_equipment.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ustb.asset.common.exception.BusinessException;
import com.ustb.asset.common.service.OperationLogService;
import com.ustb.asset.module4_venue.entity.Asset;
import com.ustb.asset.module4_venue.entity.Room;
import com.ustb.asset.module4_venue.mapper.AssetMapper;
import com.ustb.asset.module4_venue.mapper.RoomMapper;
import com.ustb.asset.module5_equipment.entity.AssetBorrow;
import com.ustb.asset.module5_equipment.mapper.AssetBorrowMapper;
import com.ustb.asset.module5_equipment.service.EquipmentService;
import com.ustb.asset.module5_equipment.service.RentCalculator;
import com.ustb.asset.module_person.entity.Employee;
import com.ustb.asset.module_person.mapper.EmployeeMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * 设备资产服务实现
 * <p>
 * <h3>业务规则</h3>
 * <ol>
 *   <li>资产状态：1 在用，2 闲置，3 报废，4 借出</li>
 *   <li>只有「在用」或「闲置」的资产可以借出</li>
 *   <li>同一资产同一时间只能有一条未归还的借用记录</li>
 *   <li><b>校内借用</b>：教职工本人，直接通过，不收费</li>
 *   <li><b>校外借用</b>：借给校外单位，须两级审核（初审 → 终审），
 *       申请即锁定资产，按原值比例收租金</li>
 *   <li>超过应还日期未归还的判定逾期</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EquipmentServiceImpl implements EquipmentService {

    /** 资产状态 */
    private static final String ASSET_IN_USE = "1";
    private static final String ASSET_IDLE = "2";
    private static final String ASSET_SCRAPPED = "3";
    private static final String ASSET_LENT = "4";

    /** 借用状态 */
    private static final String BORROW_LENT = "1";
    private static final String BORROW_RETURNED = "2";
    private static final String BORROW_OVERDUE = "3";

    /** 借用范围 */
    private static final String SCOPE_OFFSITE = "1";
    private static final String SCOPE_CAMPUS = "2";

    /** 审核状态 */
    private static final String AUDIT_FIRST = "0";    // 待初审
    private static final String AUDIT_SECOND = "1";   // 待终审
    private static final String AUDIT_PASSED = "2";   // 已通过
    private static final String AUDIT_REJECTED = "3"; // 已驳回

    private static final Map<Integer, String> TYPE_NAME = Map.of(
            5, "家具", 6, "构筑物", 7, "教学设备", 8, "电子设备", 9, "大型仪器");

    private static final Map<String, String> ASSET_STATUS_NAME = Map.of(
            "1", "在用", "2", "闲置", "3", "报废", "4", "借出");

    private static final Map<String, String> AUDIT_STATUS_NAME = Map.of(
            "0", "待初审", "1", "待终审", "2", "已通过", "3", "已驳回");

    private final AssetMapper assetMapper;
    private final AssetBorrowMapper borrowMapper;
    private final EmployeeMapper employeeMapper;
    private final RoomMapper roomMapper;
    private final OperationLogService opLog;
    private final RentCalculator rentCalculator;

    // ========================================================================
    //  资产台账
    // ========================================================================

    @Override
    public Map<String, Object> pageAssets(Integer assetType, String assetStatus, String keyword,
                                          Integer pageNum, Integer pageSize) {
        LambdaQueryWrapper<Asset> w = new LambdaQueryWrapper<>();
        w.eq(assetType != null, Asset::getAssetType, assetType)
         .eq(StringUtils.hasText(assetStatus), Asset::getAssetStatus, assetStatus);
        if (StringUtils.hasText(keyword)) {
            w.and(q -> q.like(Asset::getAssetName, keyword)
                        .or().like(Asset::getAssetNo, keyword)
                        .or().like(Asset::getAssetCategory, keyword));
        }
        w.orderByAsc(Asset::getAssetType).orderByAsc(Asset::getAssetId);

        Page<Asset> page = new Page<>(pageNum == null ? 1 : pageNum,
                                      pageSize == null ? 20 : pageSize);
        Page<Asset> res = assetMapper.selectPage(page, w);

        // 当前占用情况（含待审核的申请，申请即锁定资产）
        List<String> ids = new ArrayList<>();
        for (Asset a : res.getRecords()) {
            ids.add(a.getAssetId());
        }
        Map<String, Map<String, Object>> current = new HashMap<>();
        if (!ids.isEmpty()) {
            LambdaQueryWrapper<AssetBorrow> bw = new LambdaQueryWrapper<>();
            bw.in(AssetBorrow::getAssetId, ids).isNull(AssetBorrow::getReturnDate);
            for (AssetBorrow b : borrowMapper.selectList(bw)) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("borrowId", b.getBorrowId());
                m.put("borrowScope", b.getBorrowScope());
                m.put("scopeName", SCOPE_OFFSITE.equals(b.getBorrowScope()) ? "校外" : "校内");
                m.put("auditStatus", b.getAuditStatus());
                m.put("auditStatusName", AUDIT_STATUS_NAME.getOrDefault(b.getAuditStatus(), "-"));
                m.put("dueDate", b.getDueDate());
                m.put("overdue", b.getDueDate() != null
                        && b.getDueDate().isBefore(LocalDate.now()));

                if (SCOPE_OFFSITE.equals(b.getBorrowScope())) {
                    m.put("empName", b.getBorrowerUnit());
                    m.put("rentAmount", b.getRentAmount());
                } else {
                    Employee e = employeeMapper.selectById(b.getEmpId());
                    m.put("empName", e != null ? e.getEmpName() : b.getEmpId());
                }
                current.put(b.getAssetId(), m);
            }
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Asset a : res.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("assetId", a.getAssetId());
            m.put("assetNo", a.getAssetNo());
            m.put("assetName", a.getAssetName());
            m.put("assetType", a.getAssetType());
            m.put("typeName", TYPE_NAME.getOrDefault(a.getAssetType(), "其他"));
            m.put("assetCategory", a.getAssetCategory());
            m.put("spec", a.getSpec());
            m.put("unit", a.getUnit());
            m.put("quantity", a.getQuantity());
            m.put("origValue", a.getOrigValue());
            m.put("assetStatus", a.getAssetStatus());
            m.put("statusName", ASSET_STATUS_NAME.getOrDefault(a.getAssetStatus(), "-"));
            m.put("canBorrow", ASSET_IN_USE.equals(a.getAssetStatus())
                    || ASSET_IDLE.equals(a.getAssetStatus()));
            m.put("rateText", rentCalculator.rateText(a.getAssetType()));

            Map<String, Object> b = current.get(a.getAssetId());
            m.put("borrowed", b != null);
            if (b != null) {
                m.putAll(b);
            }
            rows.add(m);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", res.getTotal());
        out.put("pageNum", res.getCurrent());
        out.put("pageSize", res.getSize());
        out.put("records", rows);
        return out;
    }

    @Override
    public List<Map<String, Object>> statByType() {
        List<Asset> all = assetMapper.selectList(null);
        Map<Integer, int[]> agg = new TreeMap<>();

        Set<String> lentIds = new HashSet<>();
        LambdaQueryWrapper<AssetBorrow> bw = new LambdaQueryWrapper<>();
        bw.isNull(AssetBorrow::getReturnDate);
        for (AssetBorrow b : borrowMapper.selectList(bw)) {
            lentIds.add(b.getAssetId());
        }

        for (Asset a : all) {
            int[] v = agg.computeIfAbsent(a.getAssetType(), k -> new int[]{0, 0, 0});
            v[0]++;
            if (lentIds.contains(a.getAssetId())) {
                v[1]++;
            }
            v[2] += a.getOrigValue() == null ? 0 : a.getOrigValue().intValue();
        }

        List<Map<String, Object>> out = new ArrayList<>();
        for (Map.Entry<Integer, int[]> e : agg.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("assetType", e.getKey());
            m.put("typeName", TYPE_NAME.getOrDefault(e.getKey(), "其他"));
            m.put("count", e.getValue()[0]);
            m.put("lent", e.getValue()[1]);
            m.put("free", e.getValue()[0] - e.getValue()[1]);
            m.put("totalValue", e.getValue()[2]);
            m.put("rateText", rentCalculator.rateText(e.getKey()));
            out.add(m);
        }
        return out;
    }

    @Override
    public Map<String, Object> assetDetail(String assetId) {
        Asset a = assetMapper.selectById(assetId);
        if (a == null) {
            throw new BusinessException("资产不存在：" + assetId);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("assetId", a.getAssetId());
        out.put("assetNo", a.getAssetNo());
        out.put("assetName", a.getAssetName());
        out.put("assetType", a.getAssetType());
        out.put("typeName", TYPE_NAME.getOrDefault(a.getAssetType(), "其他"));
        out.put("spec", a.getSpec());
        out.put("unit", a.getUnit());
        out.put("origValue", a.getOrigValue());
        out.put("purchaseDate", a.getPurchaseDate());
        out.put("assetStatus", a.getAssetStatus());
        out.put("statusName", ASSET_STATUS_NAME.getOrDefault(a.getAssetStatus(), "-"));
        out.put("rateText", rentCalculator.rateText(a.getAssetType()));

        if (StringUtils.hasText(a.getRoomId())) {
            Room r = roomMapper.selectById(a.getRoomId());
            out.put("roomName", r != null ? r.getRoomName() : a.getRoomId());
        }

        LambdaQueryWrapper<AssetBorrow> bw = new LambdaQueryWrapper<>();
        bw.eq(AssetBorrow::getAssetId, assetId).orderByDesc(AssetBorrow::getBorrowDate);
        List<Map<String, Object>> history = new ArrayList<>();
        for (AssetBorrow b : borrowMapper.selectList(bw)) {
            history.add(brief(b));
        }
        out.put("history", history);
        return out;
    }

    /** 把借用记录转成前端可展示的摘要 */
    private Map<String, Object> brief(AssetBorrow b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("borrowId", b.getBorrowId());
        m.put("borrowScope", b.getBorrowScope());

        if (SCOPE_OFFSITE.equals(b.getBorrowScope())) {
            m.put("scopeName", "校外");
            m.put("empName", b.getBorrowerUnit());
            m.put("rentAmount", b.getRentAmount());
            m.put("rentPayStatus", b.getRentPayStatus());
        } else {
            m.put("scopeName", "校内");
            Employee e = employeeMapper.selectById(b.getEmpId());
            m.put("empName", e != null ? e.getEmpName() : b.getEmpId());
        }

        m.put("borrowDate", b.getBorrowDate());
        m.put("dueDate", b.getDueDate());
        m.put("returnDate", b.getReturnDate());
        m.put("purpose", b.getPurpose());
        m.put("auditStatus", b.getAuditStatus());
        m.put("auditStatusName", AUDIT_STATUS_NAME.getOrDefault(b.getAuditStatus(), "-"));

        String statusName;
        if (b.getReturnDate() != null) {
            statusName = "已归还";
        } else if (b.getDueDate() != null && b.getDueDate().isBefore(LocalDate.now())) {
            statusName = "已逾期";
        } else if (SCOPE_OFFSITE.equals(b.getBorrowScope())
                && !AUDIT_PASSED.equals(b.getAuditStatus())) {
            statusName = "审核中";
        } else {
            statusName = "借出中";
        }
        m.put("statusName", statusName);
        return m;
    }

    // ========================================================================
    //  借用记录查询
    // ========================================================================

    @Override
    public Map<String, Object> pageBorrows(String borrowStatus, String borrowScope,
                                           String keyword, Integer pageNum, Integer pageSize) {
        LambdaQueryWrapper<AssetBorrow> w = new LambdaQueryWrapper<>();
        w.eq(StringUtils.hasText(borrowScope), AssetBorrow::getBorrowScope, borrowScope);

        if (StringUtils.hasText(borrowStatus)) {
            switch (borrowStatus) {
                case BORROW_LENT -> w.isNull(AssetBorrow::getReturnDate);
                case BORROW_OVERDUE -> w.isNull(AssetBorrow::getReturnDate)
                                         .lt(AssetBorrow::getDueDate, LocalDate.now());
                case BORROW_RETURNED -> w.isNotNull(AssetBorrow::getReturnDate);
                default -> { }
            }
        }
        w.orderByDesc(AssetBorrow::getBorrowId);

        Page<AssetBorrow> page = new Page<>(pageNum == null ? 1 : pageNum,
                                            pageSize == null ? 20 : pageSize);
        Page<AssetBorrow> res = borrowMapper.selectPage(page, w);

        LocalDate today = LocalDate.now();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (AssetBorrow b : res.getRecords()) {
            Asset a = assetMapper.selectById(b.getAssetId());

            if (StringUtils.hasText(keyword)) {
                String kw = keyword.trim();
                Employee e = employeeMapper.selectById(b.getEmpId());
                boolean hit = (a != null && (a.getAssetName().contains(kw)
                        || a.getAssetNo().contains(kw)))
                        || (b.getBorrowerUnit() != null && b.getBorrowerUnit().contains(kw))
                        || (e != null && e.getEmpName().contains(kw));
                if (!hit) {
                    continue;
                }
            }

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("borrowId", b.getBorrowId());
            m.put("assetId", b.getAssetId());
            m.put("assetNo", a != null ? a.getAssetNo() : "-");
            m.put("assetName", a != null ? a.getAssetName() : "-");
            m.put("assetType", a != null ? TYPE_NAME.getOrDefault(a.getAssetType(), "其他") : "-");
            m.put("origValue", a != null ? a.getOrigValue() : null);

            m.put("borrowScope", b.getBorrowScope());
            m.put("scopeName", SCOPE_OFFSITE.equals(b.getBorrowScope()) ? "校外" : "校内");
            m.put("borrowerUnit", b.getBorrowerUnit());
            m.put("borrowerContact", b.getBorrowerContact());

            Employee e = employeeMapper.selectById(b.getEmpId());
            m.put("empId", b.getEmpId());
            m.put("empName", e != null ? e.getEmpName() : b.getEmpId());

            m.put("borrowDate", b.getBorrowDate());
            m.put("dueDate", b.getDueDate());
            m.put("returnDate", b.getReturnDate());
            m.put("purpose", b.getPurpose());

            // 审核信息
            m.put("auditStatus", b.getAuditStatus());
            m.put("auditStatusName", AUDIT_STATUS_NAME.getOrDefault(b.getAuditStatus(), "-"));
            m.put("auditor1Id", b.getAuditor1Id());
            m.put("auditor1Opinion", b.getAuditor1Opinion());
            m.put("auditor1Time", b.getAuditor1Time());
            m.put("auditor2Id", b.getAuditor2Id());
            m.put("auditor2Opinion", b.getAuditor2Opinion());
            m.put("auditor2Time", b.getAuditor2Time());
            m.put("rejectReason", b.getRejectReason());

            // 租金
            m.put("rentDays", b.getRentDays());
            m.put("unitPrice", b.getUnitPrice());
            m.put("discount", b.getDiscount());
            m.put("rentAmount", b.getRentAmount());
            m.put("rentPayStatus", b.getRentPayStatus());
            m.put("contractNo", b.getContractNo());

            // 状态
            String status;
            String statusName;
            if (b.getReturnDate() != null) {
                status = BORROW_RETURNED;
                statusName = "已归还";
            } else if (b.getDueDate() != null && b.getDueDate().isBefore(today)) {
                status = BORROW_OVERDUE;
                statusName = "已逾期";
                m.put("overdueDays", ChronoUnit.DAYS.between(b.getDueDate(), today));
            } else if (SCOPE_OFFSITE.equals(b.getBorrowScope())
                    && !AUDIT_PASSED.equals(b.getAuditStatus())) {
                status = BORROW_LENT;
                statusName = "审核中";
            } else {
                status = BORROW_LENT;
                statusName = "借出中";
            }
            m.put("borrowStatus", status);
            m.put("statusName", statusName);
            rows.add(m);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", res.getTotal());
        out.put("pageNum", res.getCurrent());
        out.put("pageSize", res.getSize());
        out.put("records", rows);
        return out;
    }

    // ========================================================================
    //  校内借用
    // ========================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AssetBorrow borrow(String assetId, String empId, String borrowDate,
                              String dueDate, String purpose) {
        Asset asset = checkAssetAvailable(assetId);
        Employee emp = checkEmployee(empId);
        checkDates(borrowDate, dueDate);

        AssetBorrow record = new AssetBorrow();
        record.setAssetId(assetId);
        record.setEmpId(empId);
        record.setBorrowScope(SCOPE_CAMPUS);
        record.setBorrowDate(LocalDate.parse(borrowDate));
        record.setDueDate(LocalDate.parse(dueDate));
        record.setPurpose(purpose);
        record.setAuditStatus(AUDIT_PASSED);   // 校内借用直接通过
        record.setRentPayStatus("0");
        record.setBorrowStatus(BORROW_LENT);
        record.setOperatorId("2026000003");
        borrowMapper.insert(record);

        asset.setAssetStatus(ASSET_LENT);
        assetMapper.updateById(asset);

        opLog.log("2026000003", OperationLogService.OP_ASSIGN, "ast_asset_borrow",
                record.getBorrowId(), "校内借用：" + asset.getAssetName() + " -> " + emp.getEmpName());

        log.info("校内借用成功 borrowId={} asset={} emp={}",
                record.getBorrowId(), assetId, empId);
        return record;
    }

    // ========================================================================
    //  校外借用
    // ========================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AssetBorrow applyOffsite(String assetId, String applicantEmpId,
                                    String borrowerUnit, String borrowerContact,
                                    String borrowDate, String dueDate,
                                    String purpose, String contractNo) {
        // 1. 校外借用要求更严：校外单位名称必填
        if (!StringUtils.hasText(borrowerUnit)) {
            throw new BusinessException("校外借用必须填写借用单位名称");
        }
        if (!StringUtils.hasText(purpose)) {
            throw new BusinessException("校外借用必须填写借用用途");
        }

        Asset asset = checkAssetAvailable(assetId);
        checkEmployee(applicantEmpId);
        checkDates(borrowDate, dueDate);

        // 2. 超长借用需要额外说明（防止贵重仪器长期外流）
        LocalDate bd = LocalDate.parse(borrowDate);
        LocalDate dd = LocalDate.parse(dueDate);
        int days = rentCalculator.daysBetween(bd, dd);
        if (days > 90) {
            throw new BusinessException("校外借用最长期限为 90 天，如需更长请走专项审批");
        }

        // 3. 核算租金
        BigDecimal rate = rentCalculator.rateOf(asset.getAssetType());
        BigDecimal discount = rentCalculator.discountOf(days);
        BigDecimal amount = rentCalculator.calc(asset.getOrigValue(), rate, days, discount);

        // 4. 建议合同编号（校外借用必须留痕）
        String contract = StringUtils.hasText(contractNo)
                ? contractNo
                : String.format("HT%s-WX-%03d", LocalDate.now().getYear(), System.currentTimeMillis() % 1000);

        // 5. 写入申请，状态为待初审，资产立即锁定
        AssetBorrow record = new AssetBorrow();
        record.setAssetId(assetId);
        record.setEmpId(applicantEmpId);
        record.setBorrowScope(SCOPE_OFFSITE);
        record.setBorrowerUnit(borrowerUnit);
        record.setBorrowerContact(borrowerContact);
        record.setBorrowDate(bd);
        record.setDueDate(dd);
        record.setPurpose(purpose);
        record.setAuditStatus(AUDIT_FIRST);
        record.setRentDays(days);
        record.setUnitPrice(rate);
        record.setDiscount(discount);
        record.setRentAmount(amount);
        record.setRentPayStatus("0");
        record.setContractNo(contract);
        record.setBorrowStatus(BORROW_LENT);
        record.setOperatorId(applicantEmpId);
        borrowMapper.insert(record);

        // 锁定资产，防止审核期间被别人借走
        asset.setAssetStatus(ASSET_LENT);
        assetMapper.updateById(asset);

        opLog.log(applicantEmpId, OperationLogService.OP_INSERT, "ast_asset_borrow",
                record.getBorrowId(), String.format(
                        "校外借用申请：%s 借给 %s，%d 天，预计租金 %s 元",
                        asset.getAssetName(), borrowerUnit, days, amount.toPlainString()));

        log.info("校外借用申请提交 borrowId={} asset={} unit={} 租金={}",
                record.getBorrowId(), assetId, borrowerUnit, amount);
        return record;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> audit(Long borrowId, Integer stage, String result,
                                     String auditorId, String opinion) {
        com.ustb.asset.common.auth.Permission.checkManager();   // 仅管理人员可审核资产借用
        AssetBorrow b = borrowMapper.selectById(borrowId);
        if (b == null) {
            throw new BusinessException("借用记录不存在：" + borrowId);
        }
        if (!SCOPE_OFFSITE.equals(b.getBorrowScope())) {
            throw new BusinessException("校内借用无需审核");
        }
        if (b.getReturnDate() != null) {
            throw new BusinessException("该借用已归还，无法审核");
        }

        boolean pass = "1".equals(result);
        String nowStage = b.getAuditStatus();

        // ---- 初审 ----
        if (stage != null && stage == 1) {
            if (!AUDIT_FIRST.equals(nowStage)) {
                throw new BusinessException("当前状态为「"
                        + AUDIT_STATUS_NAME.getOrDefault(nowStage, "-") + "」，不是待初审");
            }
            // 初审人不能是申请人本人（回避制度）
            if (auditorId.equals(b.getEmpId())) {
                throw new BusinessException("初审人不能是申请人本人，请由设备管理员审核");
            }

            b.setAuditor1Id(auditorId);
            b.setAuditor1Time(LocalDateTime.now());
            b.setAuditor1Opinion(opinion);

            if (pass) {
                b.setAuditStatus(AUDIT_SECOND);
            } else {
                b.setAuditStatus(AUDIT_REJECTED);
                b.setRejectReason(opinion);
                releaseAsset(b.getAssetId());
            }
            borrowMapper.updateById(b);

            opLog.log(auditorId, OperationLogService.OP_AUDIT, "ast_asset_borrow",
                    borrowId, "校外借用初审：" + (pass ? "通过" : "驳回")
                            + (opinion != null ? "（" + opinion + "）" : ""));

            log.info("初审完成 borrowId={} result={}", borrowId, result);
            return auditResult(b, "初审");

        }

        // ---- 终审 ----
        if (stage != null && stage == 2) {
            if (!AUDIT_SECOND.equals(nowStage)) {
                throw new BusinessException("当前状态为「"
                        + AUDIT_STATUS_NAME.getOrDefault(nowStage, "-") + "」，不是待终审");
            }
            // 终审人不能与初审人相同（双人复核）
            if (auditorId.equals(b.getAuditor1Id())) {
                throw new BusinessException("终审人不能与初审人为同一人，需双人复核");
            }

            b.setAuditor2Id(auditorId);
            b.setAuditor2Time(LocalDateTime.now());
            b.setAuditor2Opinion(opinion);

            if (pass) {
                b.setAuditStatus(AUDIT_PASSED);
            } else {
                b.setAuditStatus(AUDIT_REJECTED);
                b.setRejectReason(opinion);
                releaseAsset(b.getAssetId());
            }
            borrowMapper.updateById(b);

            opLog.log(auditorId, OperationLogService.OP_AUDIT, "ast_asset_borrow",
                    borrowId, "校外借用终审：" + (pass ? "批准，可借出" : "驳回")
                            + (opinion != null ? "（" + opinion + "）" : ""));

            log.info("终审完成 borrowId={} result={}", borrowId, result);
            return auditResult(b, "终审");
        }

        throw new BusinessException("审核环节只能是 1（初审）或 2（终审）");
    }

    private Map<String, Object> auditResult(AssetBorrow b, String stageName) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("borrowId", b.getBorrowId());
        out.put("stage", stageName);
        out.put("auditStatus", b.getAuditStatus());
        out.put("auditStatusName", AUDIT_STATUS_NAME.getOrDefault(b.getAuditStatus(), "-"));
        out.put("rejectReason", b.getRejectReason());
        out.put("rentAmount", b.getRentAmount());
        out.put("canLend", AUDIT_PASSED.equals(b.getAuditStatus()));
        return out;
    }

    /** 驳回时释放被锁定的资产 */
    private void releaseAsset(String assetId) {
        Asset a = assetMapper.selectById(assetId);
        if (a != null && ASSET_LENT.equals(a.getAssetStatus())) {
            a.setAssetStatus(ASSET_IN_USE);
            assetMapper.updateById(a);
        }
    }

    @Override
    public Map<String, Object> previewRent(String assetId, String borrowDate, String dueDate) {
        Asset a = assetMapper.selectById(assetId);
        if (a == null) {
            throw new BusinessException("资产不存在：" + assetId);
        }
        LocalDate bd = LocalDate.parse(borrowDate);
        LocalDate dd = LocalDate.parse(dueDate);
        if (!dd.isAfter(bd)) {
            throw new BusinessException("应还日期必须晚于借出日期");
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("assetId", a.getAssetId());
        out.put("assetName", a.getAssetName());
        out.put("typeName", TYPE_NAME.getOrDefault(a.getAssetType(), "其他"));
        out.put("origValue", a.getOrigValue());
        out.putAll(rentCalculator.calculate(a.getOrigValue(), a.getAssetType(), bd, dd));
        return out;
    }

    @Override
    public Map<String, String> rentRates() {
        return rentCalculator.allRates();
    }

    // ========================================================================
    //  归还
    // ========================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void giveBack(Long borrowId, String returnDate) {
        AssetBorrow b = borrowMapper.selectById(borrowId);
        if (b == null) {
            throw new BusinessException("借用记录不存在：" + borrowId);
        }
        if (b.getReturnDate() != null) {
            throw new BusinessException("该借用已归还，无需重复操作");
        }
        // 校外借用未通过终审的不能归还（还没借出去）
        if (SCOPE_OFFSITE.equals(b.getBorrowScope())
                && !AUDIT_PASSED.equals(b.getAuditStatus())) {
            throw new BusinessException("该校外借用尚未通过审核，无法归还");
        }

        LocalDate rd = LocalDate.parse(returnDate);
        if (rd.isBefore(b.getBorrowDate())) {
            throw new BusinessException("归还日期不能早于借出日期");
        }

        b.setReturnDate(rd);
        b.setBorrowStatus(BORROW_RETURNED);

        // 校外借用：按实际使用天数重算租金（可能提前还，也可能超期）
        if (SCOPE_OFFSITE.equals(b.getBorrowScope())) {
            Asset a = assetMapper.selectById(b.getAssetId());
            int actualDays = rentCalculator.daysBetween(b.getBorrowDate(), rd);
            BigDecimal discount = rentCalculator.discountOf(actualDays);
            BigDecimal actualAmount = rentCalculator.calc(
                    a != null ? a.getOrigValue() : null, b.getUnitPrice(), actualDays, discount);

            b.setRentDays(actualDays);
            b.setDiscount(discount);
            b.setRentAmount(actualAmount);
        }

        borrowMapper.updateById(b);
        releaseAsset(b.getAssetId());

        StringBuilder note = new StringBuilder();
        note.append(SCOPE_OFFSITE.equals(b.getBorrowScope()) ? "校外归还" : "校内归还");
        if (b.getDueDate() != null && rd.isAfter(b.getDueDate())) {
            long days = ChronoUnit.DAYS.between(b.getDueDate(), rd);
            note.append("（逾期 ").append(days).append(" 天）");
        }
        if (SCOPE_OFFSITE.equals(b.getBorrowScope())) {
            note.append("，实际租金 ").append(b.getRentAmount()).append(" 元");
        }

        opLog.log("2026000003", OperationLogService.OP_UPDATE, "ast_asset_borrow",
                borrowId, note.toString());

        log.info("归还成功 borrowId={} returnDate={} {}", borrowId, returnDate, note);
    }

    // ========================================================================
    //  校验与统计
    // ========================================================================

    /** 校验资产可借 */
    private Asset checkAssetAvailable(String assetId) {
        Asset asset = assetMapper.selectById(assetId);
        if (asset == null) {
            throw new BusinessException("资产不存在：" + assetId);
        }
        if (ASSET_SCRAPPED.equals(asset.getAssetStatus())) {
            throw new BusinessException("该资产已报废，不能借出");
        }
        if (ASSET_LENT.equals(asset.getAssetStatus())) {
            throw new BusinessException("该资产已借出或正在审核中，无法再次申请");
        }
        LambdaQueryWrapper<AssetBorrow> bw = new LambdaQueryWrapper<>();
        bw.eq(AssetBorrow::getAssetId, assetId).isNull(AssetBorrow::getReturnDate);
        if (borrowMapper.selectCount(bw) > 0) {
            throw new BusinessException("该资产存在未归还的借用记录");
        }
        return asset;
    }

    /** 校验人员在职 */
    private Employee checkEmployee(String empId) {
        Employee emp = employeeMapper.selectById(empId);
        if (emp == null) {
            throw new BusinessException("申请人不存在：" + empId);
        }
        if (!"1".equals(emp.getEmployeeStatus())) {
            throw new BusinessException("该人员已离职或调出，无法借用");
        }
        return emp;
    }

    /** 校验日期 */
    private void checkDates(String borrowDate, String dueDate) {
        if (!StringUtils.hasText(borrowDate) || !StringUtils.hasText(dueDate)) {
            throw new BusinessException("借出日期与应还日期都不能为空");
        }
        LocalDate bd = LocalDate.parse(borrowDate);
        LocalDate dd = LocalDate.parse(dueDate);
        if (!dd.isAfter(bd)) {
            throw new BusinessException("应还日期必须晚于借出日期");
        }
    }

    @Override
    public boolean isAvailable(String assetId) {
        Asset a = assetMapper.selectById(assetId);
        if (a == null) {
            return false;
        }
        return ASSET_IN_USE.equals(a.getAssetStatus()) || ASSET_IDLE.equals(a.getAssetStatus());
    }

    @Override
    public Map<String, Object> borrowStat() {
        LocalDate today = LocalDate.now();
        List<AssetBorrow> all = borrowMapper.selectList(null);

        int lent = 0, overdue = 0, returned = 0, pendingAudit = 0, offsite = 0;
        long overdueValue = 0;
        BigDecimal rentTotal = BigDecimal.ZERO, rentUnpaid = BigDecimal.ZERO;

        for (AssetBorrow b : all) {
            boolean isOffsite = SCOPE_OFFSITE.equals(b.getBorrowScope());

            if (isOffsite) {
                offsite++;
                if (b.getRentAmount() != null) {
                    rentTotal = rentTotal.add(b.getRentAmount());
                    if (!"1".equals(b.getRentPayStatus())) {
                        rentUnpaid = rentUnpaid.add(b.getRentAmount());
                    }
                }
            }

            if (b.getReturnDate() != null) {
                returned++;
            } else if (isOffsite && !AUDIT_PASSED.equals(b.getAuditStatus())) {
                pendingAudit++;
            } else if (b.getDueDate() != null && b.getDueDate().isBefore(today)) {
                overdue++;
                Asset a = assetMapper.selectById(b.getAssetId());
                if (a != null && a.getOrigValue() != null) {
                    overdueValue += a.getOrigValue().longValue();
                }
            } else {
                lent++;
            }
        }

        LambdaQueryWrapper<Asset> aw = new LambdaQueryWrapper<>();
        aw.ne(Asset::getAssetStatus, ASSET_SCRAPPED);
        long total = assetMapper.selectCount(aw);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("assetTotal", total);
        out.put("lent", lent);
        out.put("overdue", overdue);
        out.put("returned", returned);
        out.put("pendingAudit", pendingAudit);
        out.put("offsiteCount", offsite);
        out.put("available", total - lent - overdue - pendingAudit);
        out.put("overdueValue", overdueValue);
        out.put("rentTotal", rentTotal);
        out.put("rentUnpaid", rentUnpaid);
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int refreshOverdue(String today) {
        LocalDate d = StringUtils.hasText(today) ? LocalDate.parse(today) : LocalDate.now();

        LambdaQueryWrapper<AssetBorrow> w = new LambdaQueryWrapper<>();
        w.isNull(AssetBorrow::getReturnDate)
         .lt(AssetBorrow::getDueDate, d)
         .ne(AssetBorrow::getBorrowStatus, BORROW_OVERDUE);

        List<AssetBorrow> list = borrowMapper.selectList(w);
        for (AssetBorrow b : list) {
            b.setBorrowStatus(BORROW_OVERDUE);
            borrowMapper.updateById(b);
        }
        log.info("刷新逾期状态：{} 条", list.size());
        return list.size();
    }
}