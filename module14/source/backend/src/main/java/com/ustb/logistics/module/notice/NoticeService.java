package com.ustb.logistics.module.notice;

import com.ustb.logistics.common.BizException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * 公告服务。
 *
 * 状态：0 草稿 → 1 待审核 → 2 已发布 / 3 已退回；已发布可 4 撤回。
 * 正文不入库，通过 lg_file_index 引用文件（演示用本地 uploads 目录）。
 */
@Service
public class NoticeService {

    private static final int DRAFT = 0;
    private static final int PENDING = 1;
    private static final int PUBLISHED = 2;
    private static final int REJECTED = 3;
    private static final int WITHDRAWN = 4;

    private final NoticeRepository repo;

    public NoticeService(NoticeRepository repo) {
        this.repo = repo;
    }

    public List<Map<String, Object>> list(Integer status, String type, Boolean publishedOnly,
                                          String dateFrom, String dateTo) {
        return repo.list(status, type, publishedOnly, dateFrom, dateTo);
    }

    /** 详情：非发布状态只有内部人员能看到（权限在 Controller 判） */
    public Map<String, Object> detail(Long id) {
        Map<String, Object> row = repo.findById(id);
        if (row == null) {
            throw new BizException(404, "公告不存在：" + id);
        }
        return row;
    }

    public List<Map<String, Object>> availableFiles() {
        return repo.availableFiles();
    }

    public Map<String, Object> statistics() {
        return repo.statistics();
    }

    @Transactional
    public Map<String, Object> create(String title, String type, Long fileId, Long publisherId) {
        if (title == null || title.isBlank()) {
            throw new BizException("请填写公告标题");
        }
        if (title.length() > 100) {
            throw new BizException("标题不能超过 100 字");
        }
        if (type == null || type.isBlank()) {
            throw new BizException("请选择公告类型");
        }
        Long id = repo.insert(title.trim(), type, fileId, publisherId);
        return detail(id);
    }

    /** 编辑草稿或被退回的公告（仅本人或办公室） */
    @Transactional
    public Map<String, Object> update(Long id, String title, String type, Long fileId, Long operatorId, boolean office) {
        Map<String, Object> row = detail(id);
        int status = ((Number) row.get("notice_status")).intValue();
        if (status == PUBLISHED) {
            throw new BizException("已发布的公告不能编辑，请先撤回");
        }
        Long publisher = ((Number) row.get("publisher_id")).longValue();
        if (!office && !publisher.equals(operatorId)) {
            throw new BizException(403, "只能编辑自己起草的公告");
        }
        if (title == null || title.isBlank()) {
            throw new BizException("请填写公告标题");
        }
        repo.update(id, title.trim(), type, fileId);
        return detail(id);
    }

    /** 提交审核：草稿或被退回的都能提交 */
    @Transactional
    public Map<String, Object> submit(Long id) {
        Map<String, Object> row = detail(id);
        int status = ((Number) row.get("notice_status")).intValue();
        if (status != DRAFT && status != REJECTED) {
            throw new BizException("只有草稿或被退回的公告才能提交审核");
        }
        if (row.get("content_file_id") == null) {
            throw new BizException("发布前必须先绑定正文文件");
        }
        repo.submit(id);
        return detail(id);
    }

    @Transactional
    public Map<String, Object> review(Long id, Long reviewerId, boolean pass, String opinion) {
        Map<String, Object> row = detail(id);
        int status = ((Number) row.get("notice_status")).intValue();
        if (status != PENDING) {
            throw new BizException("只有待审核的公告才能审核");
        }
        if (!pass && (opinion == null || opinion.isBlank())) {
            throw new BizException("退回时必须填写审核意见");
        }
        repo.review(id, reviewerId, pass, opinion);
        return detail(id);
    }

    @Transactional
    public Map<String, Object> withdraw(Long id) {
        Map<String, Object> row = detail(id);
        int status = ((Number) row.get("notice_status")).intValue();
        if (status != PUBLISHED) {
            throw new BizException("只有已发布的公告才能撤回");
        }
        repo.withdraw(id);
        return detail(id);
    }

    @Transactional
    public void delete(Long id) {
        Map<String, Object> row = detail(id);
        int status = ((Number) row.get("notice_status")).intValue();
        if (status == PUBLISHED) {
            throw new BizException("已发布的公告不能删除，请先撤回");
        }
        repo.delete(id);
    }
}
