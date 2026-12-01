package com.ustb.asset.module3_lease.service;

import com.ustb.asset.module3_lease.entity.RentTier;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TierService {

    private final RentRuleService rentRuleService;

    public TierService(RentRuleService rentRuleService) {
        this.rentRuleService = rentRuleService;
    }

    public List<RentTier> list() {
        return rentRuleService.allTiers();
    }
}
