package cn.ustb.lib.service;

import cn.ustb.lib.common.ApiException;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReportService {

	private final JdbcTemplate jdbc;
	private static volatile BaseFont cjk;

	public ReportService(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	private static final Map<String, String> TITLES = Map.of(
			"borrow", "借阅明细", "fine", "罚款台账", "violation", "违约台账", "audit", "月度审计报告");
	private static final Map<Integer, String> OP_NAMES = Map.of(1, "新增", 2, "修改", 3, "删除", 4, "导出", 5, "登录");
	private static final Map<String, String> LABELS = new HashMap<>();
	static {
		LABELS.put("borrow_no", "借书单号"); LABELS.put("student_id", "学号"); LABELS.put("emp_id", "工号");
		LABELS.put("call_no", "索书号"); LABELS.put("borrow_date", "借阅日期"); LABELS.put("due_date", "应还日期");
		LABELS.put("return_date", "归还日期"); LABELS.put("borrow_status", "借阅状态");
		LABELS.put("fine_no", "罚款单号"); LABELS.put("fine_amount", "金额(元)"); LABELS.put("fine_type", "罚款类型");
		LABELS.put("pay_status", "缴费状态"); LABELS.put("violation_no", "违约单号"); LABELS.put("violation_type", "违约类型");
		LABELS.put("deduct_score", "扣分"); LABELS.put("handle_status", "处理状态");
		LABELS.put("category", "类别"); LABELS.put("metric", "指标"); LABELS.put("value", "数值");
	}

	public String validateMonth(String month) {
		if (month == null || !month.matches("\\d{4}-\\d{2}")) throw new ApiException(400, "月份格式应为 YYYY-MM");
		try { YearMonth.parse(month); } catch (DateTimeParseException e) { throw new ApiException(400, "月份无效"); }
		return month;
	}

	public List<Map<String, Object>> dataset(String type, String month) {
		return switch (type) {
			case "borrow" -> jdbc.queryForList("SELECT b.borrow_no, r.student_id, r.emp_id, i.call_no, b.borrow_date, b.due_date, b.return_date, b.borrow_status FROM lib_borrow b JOIN lib_reader r ON r.reader_id=b.reader_id JOIN lib_book_item i ON i.barcode=b.barcode ORDER BY b.borrow_id DESC");
			case "fine" -> jdbc.queryForList("SELECT f.fine_no, f.fine_amount, f.fine_type, f.pay_status, r.student_id, r.emp_id FROM lib_fine f JOIN lib_reader r ON r.reader_id=f.reader_id ORDER BY f.fine_id DESC");
			case "violation" -> jdbc.queryForList("SELECT v.violation_no, v.violation_type, v.deduct_score, v.handle_status, b.student_id FROM lib_violation v JOIN lib_seat_booking b ON b.booking_id=v.booking_id ORDER BY v.violation_id DESC");
			case "audit" -> auditRows(validateMonth(month));
			default -> throw new ApiException(400, "未知报表类型");
		};
	}

	public Map<String, Object> audit(String month) {
		validateMonth(month);
		String start = month + "-01";
		Map<String, Object> out = new LinkedHashMap<>();
		out.put("month", month);
		out.put("loginSuccess", count("SELECT COUNT(*) FROM lib_op_log WHERE op_type=5 AND op_result=1 AND op_time>=? AND op_time<DATE_ADD(?, INTERVAL 1 MONTH)", start));
		out.put("loginFail", count("SELECT COUNT(*) FROM lib_op_log WHERE op_type=5 AND op_result=0 AND op_time>=? AND op_time<DATE_ADD(?, INTERVAL 1 MONTH)", start));
		out.put("ops", jdbc.queryForList("SELECT op_type, COUNT(*) AS c, SUM(op_result=0) AS fail FROM lib_op_log WHERE op_time>=? AND op_time<DATE_ADD(?, INTERVAL 1 MONTH) GROUP BY op_type ORDER BY op_type", start, start));
		out.put("failedOps", jdbc.queryForList("SELECT log_id, op_account, op_type, biz_no, op_time FROM lib_op_log WHERE op_result=0 AND op_time>=? AND op_time<DATE_ADD(?, INTERVAL 1 MONTH) ORDER BY log_id DESC LIMIT 100", start, start));
		out.put("exports", jdbc.queryForList("SELECT export_no, report_type, export_time, operator FROM lib_report_export WHERE export_time>=? AND export_time<DATE_ADD(?, INTERVAL 1 MONTH) ORDER BY export_time DESC", start, start));
		out.put("fineSum", jdbc.queryForObject("SELECT COALESCE(SUM(fine_amount),0) FROM lib_fine WHERE create_time>=? AND create_time<DATE_ADD(?, INTERVAL 1 MONTH)", java.math.BigDecimal.class, start, start));
		out.put("violationCount", count("SELECT COUNT(*) FROM lib_violation WHERE create_time>=? AND create_time<DATE_ADD(?, INTERVAL 1 MONTH)", start));
		return out;
	}

	private Object count(String sql, String start) {
		return jdbc.queryForObject(sql, Long.class, start, start);
	}

	private List<Map<String, Object>> auditRows(String month) {
		var a = audit(month);
		List<Map<String, Object>> rows = new ArrayList<>();
		add(rows, "登录", "登录成功次数", a.get("loginSuccess"));
		add(rows, "登录", "登录失败次数", a.get("loginFail"));
		@SuppressWarnings("unchecked")
		var ops = (List<Map<String, Object>>) a.get("ops");
		for (var op : ops) {
			String name = OP_NAMES.getOrDefault(((Number) op.get("op_type")).intValue(), "其他");
			add(rows, "操作", name + "次数", op.get("c"));
			add(rows, "操作", name + "失败次数", op.get("fail"));
		}
		add(rows, "罚款", "当月罚款合计(元)", a.get("fineSum"));
		add(rows, "座位", "当月违约记录数", a.get("violationCount"));
		@SuppressWarnings("unchecked")
		var exports = (List<Map<String, Object>>) a.get("exports");
		add(rows, "导出", "当月报表导出次数", exports.size());
		return rows;
	}

	private void add(List<Map<String, Object>> rows, String category, String metric, Object value) {
		Map<String, Object> row = new LinkedHashMap<>();
		row.put("category", category);
		row.put("metric", metric);
		row.put("value", value);
		rows.add(row);
	}

	public byte[] render(String type, String month, String format) {
		if (!TITLES.containsKey(type)) throw new ApiException(400, "未知报表类型");
		var data = dataset(type, month);
		return switch (format) {
			case "csv" -> csv(data);
			case "xlsx" -> xlsx(type, data);
			case "pdf" -> pdf(type, month, data);
			default -> throw new ApiException(400, "未知导出格式");
		};
	}

	private byte[] csv(List<Map<String, Object>> data) {
		StringBuilder sb = new StringBuilder();
		if (!data.isEmpty()) {
			for (String k : data.get(0).keySet()) sb.append(k).append(',');
			sb.append('\n');
			for (var row : data) {
				for (Object v : row.values()) sb.append(v == null ? "" : String.valueOf(v).replace(",", "，")).append(',');
				sb.append('\n');
			}
		}
		byte[] bom = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF };
		byte[] body = sb.toString().getBytes(StandardCharsets.UTF_8);
		byte[] out = new byte[bom.length + body.length];
		System.arraycopy(bom, 0, out, 0, bom.length);
		System.arraycopy(body, 0, out, bom.length, body.length);
		return out;
	}

	private byte[] xlsx(String type, List<Map<String, Object>> data) {
		try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			Sheet sheet = wb.createSheet(TITLES.get(type));
			CellStyle head = wb.createCellStyle();
			org.apache.poi.ss.usermodel.Font hf = wb.createFont();
			hf.setBold(true);
			head.setFont(hf);
			if (!data.isEmpty()) {
				var keys = new ArrayList<>(data.get(0).keySet());
				Row hr = sheet.createRow(0);
				for (int i = 0; i < keys.size(); i++) {
					var cell = hr.createCell(i);
					cell.setCellValue(LABELS.getOrDefault(keys.get(i), keys.get(i)));
					cell.setCellStyle(head);
					sheet.setColumnWidth(i, 18 * 256);
				}
				int r = 1;
				for (var row : data) {
					Row xr = sheet.createRow(r++);
					for (int i = 0; i < keys.size(); i++) {
						Object v = row.get(keys.get(i));
						var cell = xr.createCell(i);
						if (v instanceof Number n) cell.setCellValue(n.doubleValue());
						else cell.setCellValue(v == null ? "" : String.valueOf(v));
					}
				}
			}
			wb.write(out);
			return out.toByteArray();
		} catch (Exception e) {
			throw new ApiException(500, "Excel 生成失败：" + e.getMessage());
		}
	}

	private BaseFont cjkFont() {
		if (cjk != null) return cjk;
		synchronized (ReportService.class) {
			if (cjk != null) return cjk;
			String[] candidates = { "C:/Windows/Fonts/msyh.ttc,0", "C:/Windows/Fonts/simsun.ttc,0", "C:/Windows/Fonts/simhei.ttf" };
			for (String path : candidates) {
				try {
					cjk = BaseFont.createFont(path, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
					return cjk;
				} catch (Exception ignored) { }
			}
			throw new ApiException(500, "服务器缺少中文字体，无法生成 PDF");
		}
	}

	private byte[] pdf(String type, String month, List<Map<String, Object>> data) {
		BaseFont bf = cjkFont();
		Font titleFont = new Font(bf, 14, Font.BOLD);
		Font metaFont = new Font(bf, 9, Font.NORMAL);
		Font headFont = new Font(bf, 9, Font.BOLD);
		Font cellFont = new Font(bf, 9, Font.NORMAL);
		try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			Document doc = new Document(PageSize.A4.rotate(), 36, 36, 36, 36);
			PdfWriter.getInstance(doc, out);
			doc.open();
			doc.add(new Paragraph("北京科技大学图书馆 · " + TITLES.get(type), titleFont));
			doc.add(new Paragraph((month != null ? "统计月份：" + month + "    " : "") + "导出时间：" + java.time.LocalDateTime.now().withNano(0), metaFont));
			doc.add(Chunk.NEWLINE);
			if (data.isEmpty()) {
				doc.add(new Paragraph("无数据", cellFont));
			} else {
				var keys = new ArrayList<>(data.get(0).keySet());
				PdfPTable table = new PdfPTable(keys.size());
				table.setWidthPercentage(100);
				for (String k : keys) {
					PdfPCell cell = new PdfPCell(new Paragraph(LABELS.getOrDefault(k, k), headFont));
					cell.setPadding(4);
					cell.setBackgroundColor(new java.awt.Color(238, 244, 249));
					table.addCell(cell);
				}
				for (var row : data) {
					for (String k : keys) {
						Object v = row.get(k);
						PdfPCell cell = new PdfPCell(new Paragraph(v == null ? "" : String.valueOf(v), cellFont));
						cell.setPadding(4);
						table.addCell(cell);
					}
				}
				doc.add(table);
			}
			doc.close();
			return out.toByteArray();
		} catch (ApiException e) {
			throw e;
		} catch (Exception e) {
			throw new ApiException(500, "PDF 生成失败：" + e.getMessage());
		}
	}
}
