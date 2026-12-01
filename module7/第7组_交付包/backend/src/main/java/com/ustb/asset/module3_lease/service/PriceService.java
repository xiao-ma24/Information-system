package com.ustb.asset.module3_lease.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.ustb.asset.common.exception.BusinessException;
import com.ustb.asset.module3_lease.entity.MarketPrice;
import com.ustb.asset.module3_lease.entity.Space;
import com.ustb.asset.module3_lease.mapper.MarketPriceMapper;
import com.ustb.asset.module3_lease.mapper.SpaceMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class PriceService {

    private final MarketPriceMapper priceMapper;
    private final SpaceMapper spaceMapper;
    private final RentRuleService rentRuleService;
    private final com.ustb.asset.module3_lease.mapper.LeaseSpaceAreaMapper spaceAreaMapper;

    public PriceService(MarketPriceMapper priceMapper, SpaceMapper spaceMapper, RentRuleService rentRuleService,
                        com.ustb.asset.module3_lease.mapper.LeaseSpaceAreaMapper spaceAreaMapper) {
        this.priceMapper = priceMapper;
        this.spaceMapper = spaceMapper;
        this.rentRuleService = rentRuleService;
        this.spaceAreaMapper = spaceAreaMapper;
    }

    public List<MarketPrice> list(Integer year) {
        QueryWrapper<MarketPrice> wrapper = new QueryWrapper<>();
        if (year != null) {
            wrapper.eq("effective_year", year);
        }
        wrapper.orderByAsc("district", "effective_year");
        return priceMapper.selectList(wrapper);
    }

    public int latestYear() {
        List<MarketPrice> list = priceMapper.selectList(new QueryWrapper<MarketPrice>()
                .orderByDesc("price_year").last("limit 1"));
        if (list.isEmpty() || list.get(0).getPriceYear() == null) {
            return java.time.LocalDate.now().getYear();
        }
        return list.get(0).getPriceYear();
    }

    public MarketPrice save(MarketPrice price) {
        if (price.getRegion() == null || price.getRegion().isBlank()) {
            throw new BusinessException("请选择片区");
        }
        if (price.getPriceYear() == null || price.getPriceYear() < 2000) {
            throw new BusinessException("请填写正确的价格年度");
        }
        if (price.getUnitPrice() == null || price.getUnitPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("市场指导单价必须大于 0");
        }
        MarketPrice old = priceMapper.selectOne(new QueryWrapper<MarketPrice>()
                .eq("district", price.getRegion()).eq("effective_year", price.getPriceYear()));
        if (old != null) {
            price.setPriceId(old.getPriceId());
            priceMapper.updateById(price);
        } else {
            priceMapper.insert(price);
        }
        return price;
    }

    /**
     * 房屋基准价测算：面积 × 当年市场指导单价
     */
    public List<Map<String, Object>> calc(Integer year) {
        int y = year == null ? latestYear() : year;
        // 只查周转住房，并填充其建筑面积（面积存于 ast_space）
        List<Space> spaces = spaceMapper.selectList(new QueryWrapper<Space>()
                .eq("room_type", "03").orderByAsc("building_id", "room_number"));
        java.util.Map<String, java.math.BigDecimal> areaMap = new java.util.HashMap<>();
        for (java.util.Map<String, Object> m : spaceAreaMapper.listLeaseRoomAreas()) {
            Object a = m.get("area");
            if (a instanceof java.math.BigDecimal bd) {
                areaMap.put(String.valueOf(m.get("room_id")), bd);
            }
        }
        for (Space sp : spaces) {
            sp.setArea(areaMap.get(sp.getSpaceId()));
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Space space : spaces) {
            MarketPrice price = rentRuleService.priceFor(space.getRegion(), y);
            BigDecimal base = space.getArea().multiply(price.getUnitPrice()).setScale(2, RoundingMode.HALF_UP);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("spaceId", space.getSpaceId());
            row.put("building", space.getBuilding());
            row.put("roomNo", space.getRoomNo());
            row.put("region", space.getRegion());
            row.put("area", space.getArea());
            row.put("year", y);
            row.put("unitPrice", price.getUnitPrice());
            row.put("monthlyUnit", price.getUnitPrice().divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP));
            row.put("basePrice", base);
            row.put("monthlyBase", base.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP));
            rows.add(row);
        }
        return rows;
    }

    public List<String> regions() {
        // 查全部列再取 district，避免 select 指定列导致其他字段为 null
        return priceMapper.selectList(new QueryWrapper<MarketPrice>().orderByAsc("district"))
                .stream()
                .map(MarketPrice::getRegion)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }
}
