package cn.ustb.lib.controller;

import cn.ustb.lib.common.*;
import cn.ustb.lib.service.CircService;
import cn.ustb.lib.service.PermService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/desk")
public class DeskController {

	private final JdbcTemplate jdbc;
	private final LogService logs;
	private final CircService circ;
	private final PermService perms;

	@Value("${app.upload-dir:./data/uploads}")
	private String uploadDir;

	public DeskController(JdbcTemplate jdbc, LogService logs, CircService circ, PermService perms) {
		this.jdbc = jdbc;
		this.logs = logs;
		this.circ = circ;
		this.perms = perms;
	}

	// ---------- M4.8 毕业审核 ----------
	@GetMapping("/grad")
	public ApiResponse<List<Map<String, Object>>> gradList(@RequestParam(required = false) String batch) {
		Authz.require("staff", "admin");
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT g.*, IFNULL((SELECT SUM(f.fine_amount) FROM lib_fine f
					JOIN lib_reader r ON r.reader_id=f.reader_id AND IFNULL(r.student_id,r.emp_id)=g.student_id
					WHERE f.pay_status=0), 0) AS unpaid_amount
				FROM lib_grad_review g WHERE (? IS NULL OR g.batch=?) ORDER BY g.review_no DESC
				""", batch, batch));
	}

	@PostMapping("/grad/review")
	public ApiResponse<Map<String, Object>> gradReview(@RequestBody Map<String, String> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "desk.grad");
		String studentId = body.get("studentId");
		String batch = body.getOrDefault("batch", String.valueOf(java.time.Year.now().getValue()));
		String thesisFile = body.getOrDefault("thesisFile", "").trim();
		if (!thesisFile.isEmpty() && !thesisFile.matches("grad/[0-9a-f-]+\\.pdf")) throw new ApiException(400, "附件标识无效");
		boolean fileCol = hasColumn("lib_grad_review", "thesis_file");
		if (!thesisFile.isEmpty() && !fileCol) throw new ApiException(409, "数据库尚未升级论文附件字段");
		String thesis = !thesisFile.isEmpty() ? "1" : body.getOrDefault("thesisStatus", "1");
		Integer owes = jdbc.queryForObject("""
				SELECT COUNT(*) FROM lib_borrow b JOIN lib_reader r ON r.reader_id=b.reader_id
				WHERE IFNULL(r.student_id, r.emp_id)=? AND b.borrow_status IN (0,2)
				""", Integer.class, studentId);
		Integer unpaid = jdbc.queryForObject("""
				SELECT COUNT(*) FROM lib_fine f JOIN lib_reader r ON r.reader_id=f.reader_id
				WHERE IFNULL(r.student_id, r.emp_id)=? AND f.pay_status=0
				""", Integer.class, studentId);
		int oweCheck = ((owes == null ? 0 : owes) + (unpaid == null ? 0 : unpaid)) == 0 ? 1 : 0;
		int result = oweCheck == 1 && "1".equals(thesis) ? 1 : 2;
		String dup = null;
		var exist = jdbc.queryForList("SELECT review_no FROM lib_grad_review WHERE student_id=? AND batch=?", studentId, batch);
		if (!exist.isEmpty()) {
			dup = String.valueOf(exist.get(0).get("review_no"));
		} else {
			dup = SeqUtil.no(jdbc, "lib_grad_review", "review_no", "SH");
			if (fileCol) {
				jdbc.update("""
						INSERT INTO lib_grad_review(review_no, student_id, batch, thesis_title, thesis_status, owe_check, review_result, review_time, reviewer, thesis_file)
						VALUES (?,?,?,?,?,?,?,?,?,?)
						""", dup, studentId, batch, body.getOrDefault("thesisTitle", ""), Integer.parseInt(thesis), oweCheck, result,
						new java.sql.Timestamp(new java.util.Date().getTime()), cu.userId(), thesisFile.isEmpty() ? null : thesisFile);
			} else {
				jdbc.update("""
						INSERT INTO lib_grad_review(review_no, student_id, batch, thesis_title, thesis_status, owe_check, review_result, review_time, reviewer)
						VALUES (?,?,?,?,?,?,?,?,?)
						""", dup, studentId, batch, body.getOrDefault("thesisTitle", ""), Integer.parseInt(thesis), oweCheck, result,
						new java.sql.Timestamp(new java.util.Date().getTime()), cu.userId());
			}
		}
		if (fileCol) {
			jdbc.update("UPDATE lib_grad_review SET thesis_status=?, owe_check=?, review_result=?, review_time=NOW(), reviewer=?, thesis_file=COALESCE(?, thesis_file) WHERE review_no=?",
					Integer.parseInt(thesis), oweCheck, result, cu.userId(), thesisFile.isEmpty() ? null : thesisFile, dup);
		} else {
			jdbc.update("UPDATE lib_grad_review SET thesis_status=?, owe_check=?, review_result=?, review_time=NOW(), reviewer=? WHERE review_no=?",
					Integer.parseInt(thesis), oweCheck, result, cu.userId(), dup);
		}
		logs.write(cu, 2, dup, true, req.getRemoteAddr());
		return ApiResponse.ok(Map.of("reviewNo", dup, "oweCheck", oweCheck, "result", result));
	}

	@PostMapping("/grad/upload")
	public ApiResponse<Map<String, String>> gradUpload(@RequestParam("file") MultipartFile file, HttpServletRequest req) throws Exception {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "desk.grad");
		if (!hasColumn("lib_grad_review", "thesis_file")) throw new ApiException(409, "数据库尚未升级论文附件字段");
		if (file.isEmpty() || file.getSize() > 50L * 1024 * 1024) throw new ApiException(400, "附件须为 1 字节至 50MB");
		String name = file.getOriginalFilename();
		if (name == null || !name.toLowerCase().endsWith(".pdf")) throw new ApiException(400, "仅接收 PDF 附件");
		byte[] head = file.getInputStream().readNBytes(5);
		if (head.length < 5 || head[0] != '%' || head[1] != 'P' || head[2] != 'D' || head[3] != 'F' || head[4] != '-')
			throw new ApiException(400, "文件内容不是有效 PDF");
		String id = UUID.randomUUID().toString();
		Path dir = Path.of(uploadDir, "grad");
		Files.createDirectories(dir);
		file.transferTo(dir.resolve(id + ".pdf").toAbsolutePath());
		logs.write(cu, 1, id, true, req.getRemoteAddr());
		return ApiResponse.ok(Map.of("file", "grad/" + id + ".pdf", "name", name));
	}

	@GetMapping("/grad/file")
	public ResponseEntity<Resource> gradFile(@RequestParam String reviewNo) {
		Authz.require("staff", "admin");
		if (!hasColumn("lib_grad_review", "thesis_file")) throw new ApiException(409, "数据库尚未升级论文附件字段");
		var rows = jdbc.queryForList("SELECT thesis_file FROM lib_grad_review WHERE review_no=?", reviewNo);
		if (rows.isEmpty() || rows.get(0).get("thesis_file") == null) throw new ApiException(404, "无附件");
		String rel = String.valueOf(rows.get(0).get("thesis_file"));
		if (!rel.matches("grad/[0-9a-f-]+\\.pdf")) throw new ApiException(404, "附件不存在");
		Path path = Path.of(uploadDir, rel);
		if (!Files.exists(path)) throw new ApiException(404, "附件文件缺失");
		return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
				.header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=" + reviewNo + ".pdf")
				.body(new FileSystemResource(path));
	}

	private boolean hasColumn(String table, String column) {
		Integer n = jdbc.queryForObject(
				"SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name=? AND column_name=?",
				Integer.class, table, column);
		return n != null && n > 0;
	}

	// ---------- M4.9 文献查询 ----------
	@PostMapping("/lit")
	public ApiResponse<String> litCreate(@RequestBody Map<String, String> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("reader");
		String title = body.getOrDefault("title", "").trim();
		String doi = body.getOrDefault("doi", "").trim();
		String detail = body.getOrDefault("detail", "").trim();
		String demand;
		if (!title.isEmpty()) {
			if (title.length() > 200 || doi.length() > 100 || detail.length() > 200) throw new ApiException(400, "字段长度超限");
			demand = "题名：" + title + (doi.isEmpty() ? "" : "；DOI：" + doi) + (detail.isEmpty() ? "" : "；需求：" + detail);
		} else {
			demand = body.getOrDefault("demand", "").trim();
		}
		if (demand.isEmpty() || demand.length() > 500) throw new ApiException(400, "请填写文献需求（不超过500字）");
		String no = SeqUtil.no(jdbc, "lib_lit_query", "query_no", "CX");
		if (hasColumn("lib_lit_query", "lit_title")) {
			jdbc.update("INSERT INTO lib_lit_query(query_no, applicant, demand, query_status, create_by, lit_title, doi) VALUES (?,?,?,0,?,?,?)",
					no, cu.businessId(), demand, cu.userId(), title.isEmpty() ? null : title, doi.isEmpty() ? null : doi);
		} else {
			jdbc.update("INSERT INTO lib_lit_query(query_no, applicant, demand, query_status, create_by) VALUES (?,?,?,0,?)",
					no, cu.businessId(), demand, cu.userId());
		}
		logs.write(cu, 1, no, true, req.getRemoteAddr());
		return ApiResponse.ok(no);
	}

	@GetMapping("/lit/my")
	public ApiResponse<List<Map<String, Object>>> litMy() {
		CurrentUser cu = Authz.require("reader");
		return ApiResponse.ok(jdbc.queryForList("SELECT * FROM lib_lit_query WHERE applicant=? ORDER BY query_no DESC", cu.businessId()));
	}

	@GetMapping("/lit")
	public ApiResponse<List<Map<String, Object>>> litQueue(@RequestParam(defaultValue = "open") String scope) {
		Authz.require("staff", "admin");
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT * FROM lib_lit_query WHERE (?='all' OR query_status IN (0,1)) ORDER BY query_status, query_no DESC LIMIT 200
				""", scope));
	}

	@PostMapping("/lit/{no}/feedback")
	public ApiResponse<String> litFeedback(@PathVariable String no, @RequestBody Map<String, String> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "desk.lit");
		String resource = body.getOrDefault("resource", "").trim();
		String result = body.getOrDefault("result", "").trim();
		if (resource.isEmpty() || result.isEmpty()) throw new ApiException(400, "请填写检索资源和反馈结果");
		if (resource.length() + result.length() + 2 > 200) throw new ApiException(400, "检索资源和反馈结果合计不能超过198字");
		int n = jdbc.update("UPDATE lib_lit_query SET search_resource=?, query_status=2, feedback_time=NOW(), operator=? WHERE query_no=? AND query_status IN (0,1)",
				resource + ": " + result, cu.userId(), no);
		if (n == 0) {
			throw new ApiException(400, "工单状态不允许反馈");
		}
		String applicant = jdbc.queryForObject("SELECT applicant FROM lib_lit_query WHERE query_no=?", String.class, no);
		List<Map<String, Object>> readers = jdbc.queryForList("SELECT reader_id FROM lib_reader WHERE student_id=? OR emp_id=?", applicant, applicant);
		if (!readers.isEmpty()) {
			circ.msg(((Number) readers.get(0).get("reader_id")).longValue(), 4, "您的文献查询工单 " + no + " 已反馈：" + body.getOrDefault("result", ""));
		}
		logs.write(cu, 2, no, true, req.getRemoteAddr());
		return ApiResponse.ok("已反馈");
	}

	// ---------- M4.10 论文核验 ----------
	@PostMapping("/thesis")
	public ApiResponse<Map<String, Object>> thesisSubmit(@RequestBody Map<String, String> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "desk.thesis");
		String ach = body.get("achNo");
		var exist = jdbc.queryForList("SELECT * FROM lib_thesis_verify WHERE ACH_NO=?", ach);
		if (!exist.isEmpty()) {
			return ApiResponse.ok(exist.get(0)); // idempotent: same ACH_NO returns original ticket
		}
		String no = SeqUtil.no(jdbc, "lib_thesis_verify", "verify_no", "HY");
		jdbc.update("INSERT INTO lib_thesis_verify(verify_no, ACH_NO, ACH_TITLE, verify_result, create_by) VALUES (?,?,?,?,?)",
				no, ach, body.getOrDefault("title", ""), 0, cu.userId());
		logs.write(cu, 1, no, true, req.getRemoteAddr());
		return ApiResponse.ok(jdbc.queryForMap("SELECT * FROM lib_thesis_verify WHERE verify_no=?", no));
	}

	@GetMapping("/thesis")
	public ApiResponse<List<Map<String, Object>>> thesisList(@RequestParam(defaultValue = "open") String scope) {
		Authz.require("staff", "admin");
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT * FROM lib_thesis_verify WHERE (?='all' OR verify_result=0) ORDER BY verify_no DESC LIMIT 200
				""", scope));
	}

	@PostMapping("/thesis/{no}/verify")
	public ApiResponse<String> thesisVerify(@PathVariable String no, @RequestBody Map<String, String> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "desk.thesis");
		int n = jdbc.update("UPDATE lib_thesis_verify SET compare_db=?, verify_result=?, evidence=?, verify_time=NOW() WHERE verify_no=? AND verify_result=0",
				body.getOrDefault("db", ""), Integer.parseInt(body.getOrDefault("result", "1")), body.getOrDefault("evidence", ""), no);
		if (n == 0) {
			throw new ApiException(400, "记录不存在或已核验");
		}
		logs.write(cu, 2, no, true, req.getRemoteAddr());
		return ApiResponse.ok("已核验");
	}
}
