package com.ustb.asset.module3_lease.controller;

import com.ustb.asset.common.result.Result;
import com.ustb.asset.module3_lease.entity.MarketPrice;
import com.ustb.asset.module3_lease.service.PriceService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/prices")
public class PriceController {

    private final PriceService priceService;

    public PriceController(PriceService priceService) {
        this.priceService = priceService;
    }

    @GetMapping
    public Result<List<MarketPrice>> list(@RequestParam(required = false) Integer year) {
        return Result.success(priceService.list(year));
    }

    @GetMapping("/calc")
    public Result<List<Map<String, Object>>> calc(@RequestParam(required = false) Integer year) {
        return Result.success(priceService.calc(year));
    }

    @GetMapping("/regions")
    public Result<List<String>> regions() {
        return Result.success(priceService.regions());
    }

    @PostMapping
    public Result<MarketPrice> save(@RequestBody MarketPrice price) {
        return Result.success(priceService.save(price));
    }
}
