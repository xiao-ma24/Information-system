package com.lab.reservation.service.maintenance;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.*;
import com.lab.reservation.dto.maintenance.MaterialRequestDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.entity.maintenance.MaterialRequest;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.mapper.maintenance.MaterialRequestMapper;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.vo.maintenance.MaterialRequestVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 物资申请：用户提交/查看/撤回，管理员登记外部单号并闭环完成。
 */
@Service
@RequiredArgsConstructor
public class MaterialRequestService {

    private static final String SUBMITTED = "submitted";
    private static final String LINKED = "linked";
    private static final String COMPLETED = "completed";
    private static final String CANCELLED = "cancelled";

    private final MaterialRequestMapper requests;
    private final UserMapper userMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.lab.reservation.mapper.maintenance.ConsumableStockMapper stockMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.lab.reservation.mapper.maintenance.ConsumableMovementMapper movementMapper;

    @Transactional
    public MaterialRequestVO submit(MaterialRequestDTO.Submit dto) {
        MaterialRequest request = new MaterialRequest();
        request.setRequesterId(SecurityUtil.getCurrentUserId());
        request.setItemName(dto.getItemName().trim());
        request.setQuantity(dto.getQuantity());
        request.setPurpose(dto.getPurpose().trim());
        request.setStatus(SUBMITTED);
        requests.insert(request);
        return toVOs(List.of(request)).get(0);
    }

    public PageResult<MaterialRequestVO> listMine(String status, int page, int size) {
        return list(SecurityUtil.getCurrentUserId(), status, page, size);
    }

    public PageResult<MaterialRequestVO> listAll(String status, int page, int size) {
        return list(null, status, page, size);
    }

    private PageResult<MaterialRequestVO> list(Long requesterId, String status, int page, int size) {
        LambdaQueryWrapper<MaterialRequest> query = new LambdaQueryWrapper<>();
        if (requesterId != null) query.eq(MaterialRequest::getRequesterId, requesterId);
        if (status != null && !status.isBlank()) query.eq(MaterialRequest::getStatus, status);
        query.orderByDesc(MaterialRequest::getCreatedAt).orderByDesc(MaterialRequest::getId);
        Page<MaterialRequest> result = requests.selectPage(new Page<>(page, size), query);
        return new PageResult<>(toVOs(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize(), result.getPages());
    }

    @Transactional
    public MaterialRequestVO withdraw(Long id) {
        MaterialRequest request = lock(id);
        if (!Objects.equals(request.getRequesterId(), SecurityUtil.getCurrentUserId()))
            throw new BusinessException(ErrorCode.FORBIDDEN);
        if (!SUBMITTED.equals(request.getStatus())) throw MaintenanceErrors.flowInvalid();
        request.setStatus(CANCELLED);
        requests.updateById(request);
        return toVOs(List.of(request)).get(0);
    }

    @Transactional
    public MaterialRequestVO link(Long id, MaterialRequestDTO.Link dto) {
        MaterialRequest request = lock(id);
        if (!SUBMITTED.equals(request.getStatus())) throw MaintenanceErrors.flowInvalid();
        request.setExternalOrderNo(dto.getExternalOrderNo().trim());
        request.setStatus(LINKED);
        requests.updateById(request);
        return toVOs(List.of(request)).get(0);
    }

    @Transactional
    public MaterialRequestVO issue(Long id, String note) {
        MaterialRequest request = lock(id);
        if (!SUBMITTED.equals(request.getStatus()) && !LINKED.equals(request.getStatus())) {
            throw MaintenanceErrors.flowInvalid();
        }
        if (stockMapper == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "库存服务未初始化");
        }
        String itemName = request.getItemName() != null ? request.getItemName().trim() : "";
        com.lab.reservation.entity.maintenance.ConsumableStock stock = stockMapper.selectOne(
                new LambdaQueryWrapper<com.lab.reservation.entity.maintenance.ConsumableStock>()
                        .eq(com.lab.reservation.entity.maintenance.ConsumableStock::getName, itemName)
                        .last("FOR UPDATE"));
        if (stock == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(),
                    "库存中未找到物资「" + itemName + "」，请先新增入库或登记外部采购");
        }
        int currentQty = stock.getQuantity() != null ? stock.getQuantity() : 0;
        int needQty = request.getQuantity() != null ? request.getQuantity() : 0;
        if (needQty <= 0 || currentQty < needQty) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(),
                    "库存不足：「" + itemName + "」当前仅剩 " + currentQty + " " + stock.getUnit()
                            + "，不足发放 " + needQty + " " + stock.getUnit() + "，请先入库补货");
        }
        stock.setQuantity(currentQty - needQty);
        stockMapper.updateById(stock);

        if (movementMapper != null) {
            User requester = request.getRequesterId() != null ? userMapper.selectById(request.getRequesterId()) : null;
            String requesterName = requester != null ? requester.getRealName() : "教师";
            com.lab.reservation.entity.maintenance.ConsumableMovement mv =
                    new com.lab.reservation.entity.maintenance.ConsumableMovement();
            mv.setStockId(stock.getId());
            mv.setChangeQuantity(-needQty);
            mv.setReason("教师领用发放：" + requesterName + "（" + request.getPurpose() + "）");
            mv.setOperatorId(SecurityUtil.getCurrentUserId() != null ? SecurityUtil.getCurrentUserId() : 1L);
            movementMapper.insert(mv);
        }

        String finalNote = (note != null && !note.isBlank())
                ? note.trim()
                : "已从实验室库存发放 " + needQty + " " + stock.getUnit();
        request.setResultNote(finalNote);
        request.setStatus(COMPLETED);
        requests.updateById(request);
        return toVOs(List.of(request)).get(0);
    }

    @Transactional
    public MaterialRequestVO complete(Long id, MaterialRequestDTO.Complete dto) {
        MaterialRequest request = lock(id);
        if (!LINKED.equals(request.getStatus())) throw MaintenanceErrors.flowInvalid();
        request.setResultNote(dto.getResultNote().trim());
        request.setStatus(COMPLETED);
        requests.updateById(request);
        syncStockOnComplete(request);
        return toVOs(List.of(request)).get(0);
    }

    private void syncStockOnComplete(MaterialRequest request) {
        if (stockMapper == null || request.getItemName() == null || request.getQuantity() == null || request.getQuantity() <= 0) {
            return;
        }
        try {
            com.lab.reservation.entity.maintenance.ConsumableStock stock = stockMapper.selectOne(
                    new LambdaQueryWrapper<com.lab.reservation.entity.maintenance.ConsumableStock>()
                            .eq(com.lab.reservation.entity.maintenance.ConsumableStock::getName, request.getItemName().trim())
                            .last("LIMIT 1"));
            if (stock != null) {
                stock.setQuantity((stock.getQuantity() != null ? stock.getQuantity() : 0) + request.getQuantity());
                stockMapper.updateById(stock);
                if (movementMapper != null) {
                    com.lab.reservation.entity.maintenance.ConsumableMovement mv =
                            new com.lab.reservation.entity.maintenance.ConsumableMovement();
                    mv.setStockId(stock.getId());
                    mv.setChangeQuantity(request.getQuantity());
                    mv.setReason("物资申报到库入库（" + (request.getExternalOrderNo() != null ? request.getExternalOrderNo() : "#" + request.getId()) + "）");
                    mv.setOperatorId(SecurityUtil.getCurrentUserId() != null ? SecurityUtil.getCurrentUserId() : 1L);
                    movementMapper.insert(mv);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private MaterialRequest lock(Long id) {
        MaterialRequest request = requests.selectOne(new LambdaQueryWrapper<MaterialRequest>()
                .eq(MaterialRequest::getId, id).last("FOR UPDATE"));
        if (request == null) throw MaintenanceErrors.materialRequestNotFound();
        return request;
    }

    private List<MaterialRequestVO> toVOs(List<MaterialRequest> rows) {
        if (rows.isEmpty()) return List.of();
        Set<Long> requesterIds = rows.stream().map(MaterialRequest::getRequesterId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> names = requesterIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(requesterIds).stream()
                .collect(Collectors.toMap(User::getId, User::getRealName));
        return rows.stream().map(row -> {
            MaterialRequestVO vo = new MaterialRequestVO();
            vo.setId(row.getId());
            vo.setRequesterId(row.getRequesterId());
            vo.setRequesterName(names.get(row.getRequesterId()));
            vo.setItemName(row.getItemName());
            vo.setQuantity(row.getQuantity());
            vo.setPurpose(row.getPurpose());
            vo.setStatus(row.getStatus());
            vo.setExternalOrderNo(row.getExternalOrderNo());
            vo.setResultNote(row.getResultNote());
            vo.setCreatedAt(row.getCreatedAt());
            vo.setUpdatedAt(row.getUpdatedAt());
            return vo;
        }).collect(Collectors.toList());
    }
}
