package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.SoftwareDTO;
import com.lab.reservation.entity.Lab;
import com.lab.reservation.entity.LabSoftwareRel;
import com.lab.reservation.entity.Software;
import com.lab.reservation.mapper.LabMapper;
import com.lab.reservation.mapper.LabSoftwareRelMapper;
import com.lab.reservation.mapper.SoftwareMapper;
import com.lab.reservation.service.SoftwareService;
import com.lab.reservation.util.ConvertUtil;
import com.lab.reservation.vo.SoftwareVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SoftwareServiceImpl implements SoftwareService {

    private static final int DUE_WARNING_DAYS = 14;

    private final SoftwareMapper softwareMapper;
    private final LabSoftwareRelMapper relMapper;
    private final LabMapper labMapper;

    @Override
    public PageResult<SoftwareVO> getSoftwareList(String keyword, String category, Boolean dueOnly, int page, int size) {
        LambdaQueryWrapper<Software> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(Software::getName, kw)
                    .or().like(Software::getPublisher, kw)
                    .or().like(Software::getFeatures, kw));
        }
        if (category != null && !category.isBlank()) {
            wrapper.eq(Software::getCategory, category.trim());
        }
        if (Boolean.TRUE.equals(dueOnly)) {
            wrapper.isNotNull(Software::getNextUpdateDate)
                    .le(Software::getNextUpdateDate, LocalDate.now().plusDays(DUE_WARNING_DAYS));
        }
        wrapper.orderByAsc(Software::getNextUpdateDate).orderByDesc(Software::getId);

        Page<Software> pageResult = softwareMapper.selectPage(new Page<>(page, size), wrapper);
        List<SoftwareVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return new PageResult<>(records, pageResult.getTotal(), pageResult.getCurrent(),
                pageResult.getSize(), pageResult.getPages());
    }

    @Override
    public SoftwareVO getSoftwareDetail(Long id) {
        Software software = softwareMapper.selectById(id);
        if (software == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return toVO(software);
    }

    @Override
    public List<SoftwareVO> getDueUpdates() {
        List<Software> list = softwareMapper.selectList(new LambdaQueryWrapper<Software>()
                .isNotNull(Software::getNextUpdateDate)
                .le(Software::getNextUpdateDate, LocalDate.now().plusDays(DUE_WARNING_DAYS))
                .orderByAsc(Software::getNextUpdateDate));
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public SoftwareVO createSoftware(SoftwareDTO.CreateRequest request) {
        Software software = new Software();
        applyRequest(software, request);
        if (software.getLastUpdatedDate() == null) {
            software.setLastUpdatedDate(LocalDate.now());
        }
        software.setStatus(computeStatus(software.getNextUpdateDate()));
        softwareMapper.insert(software);
        syncLabs(software.getId(), request.getLabIds());
        return toVO(software);
    }

    @Override
    @Transactional
    public SoftwareVO updateSoftware(Long id, SoftwareDTO.CreateRequest request) {
        Software software = softwareMapper.selectById(id);
        if (software == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        applyRequest(software, request);
        software.setStatus(computeStatus(software.getNextUpdateDate()));
        softwareMapper.updateById(software);
        if (request.getLabIds() != null) {
            syncLabs(id, request.getLabIds());
        }
        return toVO(software);
    }

    @Override
    @Transactional
    public SoftwareVO completeUpdate(Long id, SoftwareDTO.CompleteUpdateRequest request) {
        Software software = softwareMapper.selectById(id);
        if (software == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        software.setVersion(request.getVersion().trim());
        software.setLastUpdatedDate(LocalDate.now());
        if (request.getNextUpdateDate() != null && !request.getNextUpdateDate().isBlank()) {
            software.setNextUpdateDate(LocalDate.parse(request.getNextUpdateDate().trim()));
        } else {
            software.setNextUpdateDate(LocalDate.now().plusMonths(6));
        }
        if (request.getRemark() != null && !request.getRemark().isBlank()) {
            software.setRemark(request.getRemark().trim());
        }
        software.setStatus(computeStatus(software.getNextUpdateDate()));
        softwareMapper.updateById(software);
        return toVO(software);
    }

    @Override
    @Transactional
    public void deleteSoftware(Long id) {
        Software software = softwareMapper.selectById(id);
        if (software == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        relMapper.delete(new LambdaQueryWrapper<LabSoftwareRel>().eq(LabSoftwareRel::getSoftwareId, id));
        softwareMapper.deleteById(id);
    }

    private void applyRequest(Software software, SoftwareDTO.CreateRequest request) {
        software.setName(request.getName().trim());
        software.setVersion(request.getVersion().trim());
        software.setCategory(request.getCategory() != null && !request.getCategory().isBlank()
                ? request.getCategory().trim() : "专业教学软件");
        software.setFeatures(request.getFeatures());
        software.setPublisher(request.getPublisher() != null ? request.getPublisher().trim() : "");
        software.setVendorContact(request.getVendorContact());
        software.setVendorPhone(request.getVendorPhone());
        software.setLicenseType(request.getLicenseType() != null && !request.getLicenseType().isBlank()
                ? request.getLicenseType().trim() : "校园批量授权");
        if (request.getLastUpdatedDate() != null && !request.getLastUpdatedDate().isBlank()) {
            software.setLastUpdatedDate(LocalDate.parse(request.getLastUpdatedDate().trim()));
        }
        if (request.getNextUpdateDate() != null && !request.getNextUpdateDate().isBlank()) {
            software.setNextUpdateDate(LocalDate.parse(request.getNextUpdateDate().trim()));
        } else {
            software.setNextUpdateDate(null);
        }
        software.setRemark(request.getRemark());
    }

    private void syncLabs(Long softwareId, List<Long> labIds) {
        if (labIds == null) return;
        relMapper.delete(new LambdaQueryWrapper<LabSoftwareRel>().eq(LabSoftwareRel::getSoftwareId, softwareId));
        for (Long labId : labIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList())) {
            LabSoftwareRel rel = new LabSoftwareRel();
            rel.setLabId(labId);
            rel.setSoftwareId(softwareId);
            relMapper.insert(rel);
        }
    }

    public static String computeStatus(LocalDate nextUpdateDate) {
        if (nextUpdateDate == null) return "normal";
        long days = ChronoUnit.DAYS.between(LocalDate.now(), nextUpdateDate);
        if (days < 0) return "overdue";
        if (days <= DUE_WARNING_DAYS) return "due_soon";
        return "normal";
    }

    public SoftwareVO toVO(Software s) {
        SoftwareVO vo = new SoftwareVO();
        vo.setId(s.getId());
        vo.setName(s.getName());
        vo.setVersion(s.getVersion());
        vo.setCategory(s.getCategory());
        vo.setFeatures(s.getFeatures());
        vo.setPublisher(s.getPublisher());
        vo.setVendorContact(s.getVendorContact());
        vo.setVendorPhone(s.getVendorPhone());
        vo.setLicenseType(s.getLicenseType());
        vo.setLastUpdatedDate(s.getLastUpdatedDate() != null ? s.getLastUpdatedDate().toString() : null);
        vo.setNextUpdateDate(s.getNextUpdateDate() != null ? s.getNextUpdateDate().toString() : null);
        String computed = computeStatus(s.getNextUpdateDate());
        vo.setStatus(computed);
        if (s.getNextUpdateDate() != null) {
            long days = ChronoUnit.DAYS.between(LocalDate.now(), s.getNextUpdateDate());
            vo.setDaysUntilUpdate((int) days);
            vo.setUpdateAlert(days <= DUE_WARNING_DAYS);
        } else {
            vo.setUpdateAlert(false);
        }
        vo.setRemark(s.getRemark());
        vo.setCreatedAt(ConvertUtil.formatDateTime(s.getCreatedAt()));
        vo.setUpdatedAt(ConvertUtil.formatDateTime(s.getUpdatedAt()));

        List<LabSoftwareRel> rels = relMapper.selectList(
                new LambdaQueryWrapper<LabSoftwareRel>().eq(LabSoftwareRel::getSoftwareId, s.getId()));
        List<Long> labIds = rels.stream().map(LabSoftwareRel::getLabId).distinct().collect(Collectors.toList());
        vo.setLabIds(labIds);
        if (!labIds.isEmpty()) {
            List<Lab> labs = labMapper.selectBatchIds(labIds);
            vo.setDeployedLabs(labs.stream().map(lab -> {
                SoftwareVO.DeployedLabItem item = new SoftwareVO.DeployedLabItem();
                item.setId(lab.getId());
                item.setName(lab.getName());
                item.setLocation(lab.getLocation());
                item.setLabType(lab.getLabType());
                return item;
            }).collect(Collectors.toList()));
        } else {
            vo.setDeployedLabs(Collections.emptyList());
        }
        return vo;
    }
}
