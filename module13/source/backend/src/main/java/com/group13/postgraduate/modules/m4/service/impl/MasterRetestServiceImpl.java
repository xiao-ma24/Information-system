package com.group13.postgraduate.modules.m4.service.impl;

import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.common.auth.ManagementScope;
import com.group13.postgraduate.modules.m4.model.dto.MasterRetestDetails;
import com.group13.postgraduate.modules.m4.model.dto.MasterRetestRequests;
import com.group13.postgraduate.modules.m4.model.entity.MasterRetestApplication;
import com.group13.postgraduate.modules.m4.model.entity.MasterRetestApplication.ReviewStatus;
import com.group13.postgraduate.modules.m4.model.entity.MasterRetestScore;
import com.group13.postgraduate.modules.m4.model.entity.MasterRetestScore.RetestResult;
import com.group13.postgraduate.modules.m4.repository.JdbcMasterRetestRepository;
import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore;
import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.Operation;
import com.group13.postgraduate.modules.m4.service.MasterRetestService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.HashSet;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@Profile("auth-mysql & cloud-mysql")
public class MasterRetestServiceImpl implements MasterRetestService {
    private final M4WorkflowStore db;
    private final JdbcMasterRetestRepository records;

    public MasterRetestServiceImpl(M4WorkflowStore db, JdbcMasterRetestRepository records) {
        this.db = db;
        this.records = records;
    }

    @Override
    public List<MasterRetestApplication> list(String unitId, String batchId) {
        return records.list(db.scope(unitId, batchId, Operation.MASTER_VIEW).management());
    }

    @Override
    public MasterRetestDetails detail(String unitId, String batchId, long id) {
        return details(db.scope(unitId, batchId, Operation.MASTER_VIEW).management(), id);
    }

    @Override
    public MasterRetestDetails review(String unitId, String batchId, long id, MasterRetestRequests.Review input) {
        var authorization = db.scope(unitId, batchId, Operation.MASTER_REVIEW);
        var scope = authorization.management();
        if (input.status() == ReviewStatus.PENDING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REVIEW", "请选择通过或不通过");
        }
        return records.inTransaction(() -> {
            var item = find(scope, id, true);
            if (item.reviewStatus() != ReviewStatus.PENDING) {
                if (item.reviewStatus() == input.status() && Objects.equals(item.reviewNote(), input.note().strip())) {
                    return new MasterRetestDetails(item, records.scores(id));
                }
                throw conflict("资格已核验，请刷新后查看现有结论");
            }
            if (input.status() == ReviewStatus.PASSED) {
                requireCatalog(item);
                if (!records.hasReportedMaterial(id)) throw conflict("缺少来源复试资格材料");
                if (!"MASTER_FIRST".equals(item.selectionCategory()) && item.retestConfirmedAt() == null) {
                    throw conflict("推免和调剂须有该志愿的复试确认记录");
                }
            }
            records.review(id, input, authorization.actorId());
            return details(scope, id);
        });
    }

    @Override
    public MasterRetestDetails recordScore(String unitId, String batchId, long id, MasterRetestRequests.Score input) {
        var authorization = db.scope(unitId, batchId, Operation.MASTER_SCORE);
        var scope = authorization.management();
        if ((input.result() == RetestResult.ABSENT) != (input.retestScore() == null)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RETEST_SCORE",
                    "缺考时复试成绩留空，合格或不合格时填写复试成绩");
        }
        var codes = new HashSet<String>();
        if (input.result() == RetestResult.ABSENT && !input.reportedBonuses().isEmpty()
                || input.reportedBonuses().stream().anyMatch(bonus -> !codes.add(bonus.code()))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_BONUS", "缺考不能登记加分，同一加分项不能重复");
        }
        return records.inTransaction(() -> {
            var item = find(scope, id, true);
            requireCatalog(item);
            if (item.reviewStatus() != ReviewStatus.PASSED) {
                throw conflict("通过复试资格核验后才能登记成绩");
            }
            boolean exempt = "MASTER_EXEMPT".equals(item.selectionCategory());
            var ref = JdbcMasterRetestRepository.normalRef(input.initialScoreRef());
            if (exempt && (input.initialScore() != null || ref != null)
                    || !exempt && (input.initialScore() == null || ref == null)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_INITIAL_SCORE",
                        exempt ? "推免无需初试成绩" : "一志愿和调剂须填写初试成绩及依据");
            }
            var history = records.scores(id);
            int latest = history.isEmpty() ? 0 : history.getFirst().version();
            if (latest > 0 && input.expectedVersion() >= latest - 1 && input.expectedVersion() <= latest
                    && sameScore(history.getFirst(), input)) {
                return new MasterRetestDetails(item, history);
            }
            if (input.expectedVersion() != latest) {
                throw conflict("成绩已更新，请刷新后核对最新版本");
            }
            records.recordScore(id, latest + 1, input, authorization.actorId());
            return new MasterRetestDetails(item, records.scores(id));
        });
    }

    private MasterRetestApplication find(ManagementScope scope, long id, boolean lock) {
        return records.find(scope, id, lock).orElseThrow(ApiException::notFound);
    }

    private MasterRetestDetails details(ManagementScope scope, long id) {
        return new MasterRetestDetails(find(scope, id, false), records.scores(id));
    }

    private static void requireCatalog(MasterRetestApplication item) {
        if (!item.catalogReady()) {
            throw conflict("当前目录或关联导师资格不可用，请核对来源记录");
        }
    }

    private static boolean sameScore(MasterRetestScore current, MasterRetestRequests.Score input) {
        return current.result() == input.result() && equalDecimal(current.initialScore(), input.initialScore())
                && Objects.equals(current.initialScoreRef(), JdbcMasterRetestRepository.normalRef(input.initialScoreRef()))
                && equalDecimal(current.retestScore(), input.retestScore())
                && current.bonuses().size() == input.reportedBonuses().size()
                && current.bonuses().stream().allMatch(old -> input.reportedBonuses().stream().anyMatch(bonus ->
                    old.code().equals(bonus.code()) && equalDecimal(old.score(), bonus.score())
                        && old.sourceRef().equals(bonus.sourceRef().strip())));
    }

    private static boolean equalDecimal(BigDecimal left, BigDecimal right) {
        return left == right || (left != null && right != null && left.compareTo(right) == 0);
    }

    private static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, "MASTER_RETEST_CONFLICT", message);
    }
}
