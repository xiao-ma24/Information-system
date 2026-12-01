package com.lab.reservation.service.maintenance;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.*;
import com.lab.reservation.dto.maintenance.ConsumableDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.entity.maintenance.ConsumableMovement;
import com.lab.reservation.entity.maintenance.ConsumableStock;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.mapper.maintenance.ConsumableMovementMapper;
import com.lab.reservation.mapper.maintenance.ConsumableStockMapper;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.vo.maintenance.ConsumableMovementVO;
import com.lab.reservation.vo.maintenance.ConsumableStockVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 耗材库存：管理员维护，所有数量变动都追加流水；出库以条件更新防止并发超领。
 */
@Service
@RequiredArgsConstructor
public class ConsumableService {

    private final ConsumableStockMapper stocks;
    private final ConsumableMovementMapper movements;
    private final UserMapper userMapper;

    @Transactional
    public ConsumableStockVO create(ConsumableDTO.Create dto) {
        ConsumableStock stock = new ConsumableStock();
        stock.setName(dto.getName().trim());
        stock.setUnit(dto.getUnit().trim());
        stock.setQuantity(dto.getQuantity());
        stock.setWarningThreshold(dto.getWarningThreshold());
        try {
            stocks.insert(stock);
        } catch (DuplicateKeyException duplicate) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "同名同单位耗材已存在");
        }
        if (dto.getQuantity() > 0) writeMovement(stock.getId(), dto.getQuantity(), "初始入库");
        return toVO(stock);
    }

    @Transactional
    public ConsumableStockVO update(Long id, ConsumableDTO.Update dto) {
        ConsumableStock stock = requireStock(id);
        stock.setName(dto.getName().trim());
        stock.setUnit(dto.getUnit().trim());
        stock.setWarningThreshold(dto.getWarningThreshold());
        try {
            stocks.updateById(stock);
        } catch (DuplicateKeyException duplicate) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "同名同单位耗材已存在");
        }
        return toVO(stock);
    }

    public PageResult<ConsumableStockVO> list(String keyword, Boolean lowStock, int page, int size) {
        LambdaQueryWrapper<ConsumableStock> query = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) query.like(ConsumableStock::getName, keyword.trim());
        if (Boolean.TRUE.equals(lowStock)) query.apply("quantity <= warning_threshold");
        query.orderByAsc(ConsumableStock::getName).orderByAsc(ConsumableStock::getId);
        Page<ConsumableStock> result = stocks.selectPage(new Page<>(page, size), query);
        return new PageResult<>(result.getRecords().stream().map(this::toVO).collect(Collectors.toList()),
                result.getTotal(), result.getCurrent(), result.getSize(), result.getPages());
    }

    public List<ConsumableStockVO> lowStock() {
        return stocks.selectList(new LambdaQueryWrapper<ConsumableStock>()
                        .apply("quantity <= warning_threshold")
                        .orderByAsc(ConsumableStock::getName))
                .stream().map(this::toVO).collect(Collectors.toList());
    }

    public List<ConsumableMovementVO> movements(Long stockId) {
        requireStock(stockId);
        List<ConsumableMovement> rows = movements.selectList(new LambdaQueryWrapper<ConsumableMovement>()
                .eq(ConsumableMovement::getStockId, stockId).orderByDesc(ConsumableMovement::getId));
        return toMovementVOs(rows);
    }

    @Transactional
    public ConsumableStockVO stockIn(Long id, ConsumableDTO.StockChange dto) {
        ConsumableStock stock = stocks.selectOne(new LambdaQueryWrapper<ConsumableStock>()
                .eq(ConsumableStock::getId, id).last("FOR UPDATE"));
        if (stock == null) throw new BusinessException(ErrorCode.NOT_FOUND);
        stock.setQuantity(stock.getQuantity() + dto.getQuantity());
        stocks.updateById(stock);
        writeMovement(id, dto.getQuantity(), dto.getReason().trim());
        return toVO(stock);
    }

    @Transactional
    public ConsumableStockVO stockOut(Long id, ConsumableDTO.StockChange dto) {
        requireStock(id);
        int changed = stocks.update(null, new UpdateWrapper<ConsumableStock>()
                .eq("id", id)
                .ge("quantity", dto.getQuantity())
                .setSql("quantity = quantity - " + dto.getQuantity()));
        if (changed != 1) throw MaintenanceErrors.stockInsufficient();
        writeMovement(id, -dto.getQuantity(), dto.getReason().trim());
        return toVO(requireStock(id));
    }

    private ConsumableStock requireStock(Long id) {
        ConsumableStock stock = stocks.selectById(id);
        if (stock == null) throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "耗材不存在");
        return stock;
    }

    private void writeMovement(Long stockId, int change, String reason) {
        ConsumableMovement movement = new ConsumableMovement();
        movement.setStockId(stockId);
        movement.setChangeQuantity(change);
        movement.setReason(reason);
        movement.setOperatorId(SecurityUtil.getCurrentUserId());
        movements.insert(movement);
    }

    private ConsumableStockVO toVO(ConsumableStock stock) {
        ConsumableStockVO vo = new ConsumableStockVO();
        vo.setId(stock.getId());
        vo.setMaterialCode(stock.getMaterialCode());
        vo.setName(stock.getName());
        vo.setUnit(stock.getUnit());
        vo.setQuantity(stock.getQuantity());
        vo.setWarningThreshold(stock.getWarningThreshold());
        vo.setLowStock(stock.getQuantity() <= stock.getWarningThreshold());
        vo.setCreatedAt(stock.getCreatedAt());
        vo.setUpdatedAt(stock.getUpdatedAt());
        return vo;
    }

    private List<ConsumableMovementVO> toMovementVOs(List<ConsumableMovement> rows) {
        if (rows.isEmpty()) return List.of();
        Set<Long> stockIds = rows.stream().map(ConsumableMovement::getStockId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> stockNames = stockIds.isEmpty() ? Map.of()
                : stocks.selectBatchIds(stockIds).stream()
                .collect(Collectors.toMap(ConsumableStock::getId, ConsumableStock::getName));
        Set<Long> operatorIds = rows.stream().map(ConsumableMovement::getOperatorId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> operatorNames = operatorIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(operatorIds).stream()
                .collect(Collectors.toMap(User::getId, User::getRealName));
        return rows.stream().map(row -> {
            ConsumableMovementVO vo = new ConsumableMovementVO();
            vo.setId(row.getId());
            vo.setStockId(row.getStockId());
            vo.setStockName(stockNames.get(row.getStockId()));
            vo.setChangeQuantity(row.getChangeQuantity());
            vo.setReason(row.getReason());
            vo.setOperatorId(row.getOperatorId());
            vo.setOperatorName(operatorNames.get(row.getOperatorId()));
            vo.setCreatedAt(row.getCreatedAt());
            return vo;
        }).collect(Collectors.toList());
    }
}
