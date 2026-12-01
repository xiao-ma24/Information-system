package com.ustb.asset.module3_lease.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.ustb.asset.common.exception.BusinessException;
import com.ustb.asset.module3_lease.entity.MarketPrice;
import com.ustb.asset.module3_lease.entity.RentTier;
import com.ustb.asset.module3_lease.entity.Space;
import com.ustb.asset.module3_lease.mapper.MarketPriceMapper;
import com.ustb.asset.module3_lease.mapper.RentTierMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 计费规则：基准价 = 建筑面积 × 当年市场指导单价；应收租金 = 基准价 × 档位系数。
 */
@Service
public class RentRuleService {

    private final RentTierMapper tierMapper;
    private final MarketPriceMapper priceMapper;

    public RentRuleService(RentTierMapper tierMapper, MarketPriceMapper priceMapper) {
        this.tierMapper = tierMapper;
        this.priceMapper = priceMapper;
    }

    public List<RentTier> allTiers() {
        return tierMapper.selectList(new QueryWrapper<RentTier>().orderByAsc("year_from"));
    }

    public RentTier matchTier(int leaseYears) {
        return allTiers().stream()
                .filter(t -> t.getYearFrom() <= leaseYears
                        && (t.getYearTo() == null || leaseYears <= t.getYearTo()))
                .findFirst()
                .orElseThrow(() -> new BusinessException("未配置租住年限 " + leaseYears + " 年对应的租金档位"));
    }

    public MarketPrice priceFor(String region, int year) {
        MarketPrice exact = priceMapper.selectOne(new QueryWrapper<MarketPrice>()
                .eq("district", region).eq("effective_year", year));
        if (exact != null) {
            return exact;
        }
        List<MarketPrice> list = priceMapper.selectList(new QueryWrapper<MarketPrice>()
                .eq("district", region).le("effective_year", year).orderByDesc("effective_year"));
        if (list.isEmpty()) {
            throw new BusinessException("片区【" + region + "】缺少 " + year + " 年度的市场指导价，请先在房屋计价中维护");
        }
        return list.get(0);
    }

    public BigDecimal basePrice(Space space, int year) {
        MarketPrice price = priceFor(space.getRegion(), year);
        return space.getArea().multiply(price.getUnitPrice()).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal amount(Space space, int year, RentTier tier) {
        return basePrice(space, year).multiply(tier.getCoefficient()).setScale(2, RoundingMode.HALF_UP);
    }

    public String levelName(String level) {
        if (level == null) {
            return "未定级";
        }
        return switch (level) {
            case "A" -> "A 类 领军人才";
            case "B" -> "B 类 拔尖人才";
            case "C" -> "C 类 青年英才";
            case "D" -> "D 类 青年骨干";
            default -> level + " 类";
        };
    }
}
