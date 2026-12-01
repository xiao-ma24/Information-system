package com.group13.postgraduate.modules.m4.service.impl;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipInputStream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

class HandoffWorkbookTest {
    private static final String NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";

    @Test
    void writesTheFourColumnsAsTextInTheirExactOrder() throws Exception {
        var contents = HandoffWorkbook.create(List.of(
                new HandoffWorkbook.Row("00017", "课堂示例甲", "计算机科学与技术", "A01234"),
                new HandoffWorkbook.Row("00018", "课堂示例乙", "材料科学 & 工程 <方向>", "B00029")));
        assertThat(sheetRows(contents)).containsExactly(
                List.of("录取证书编号", "姓名", "录取专业", "网上报道登录码"),
                List.of("00017", "课堂示例甲", "计算机科学与技术", "A01234"),
                List.of("00018", "课堂示例乙", "材料科学 & 工程 <方向>", "B00029"));
    }

    private static List<List<String>> sheetRows(byte[] workbook) throws Exception {
        try (var zip = new ZipInputStream(new ByteArrayInputStream(workbook), StandardCharsets.UTF_8)) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (!"xl/worksheets/sheet1.xml".equals(entry.getName())) continue;
                var factory = DocumentBuilderFactory.newDefaultNSInstance();
                factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
                var document = factory.newDocumentBuilder().parse(new ByteArrayInputStream(zip.readAllBytes()));
                var rows = document.getElementsByTagNameNS(NS, "row");
                var result = new ArrayList<List<String>>();
                for (int i = 0; i < rows.getLength(); i++) {
                    var cells = ((Element) rows.item(i)).getElementsByTagNameNS(NS, "c");
                    var values = new ArrayList<String>();
                    for (int j = 0; j < cells.getLength(); j++) {
                        var cell = (Element) cells.item(j);
                        assertThat(cell.getAttribute("r")).isEqualTo("%c%d".formatted('A' + j, i + 1));
                        assertThat(cell.getAttribute("t")).isEqualTo("inlineStr");
                        values.add(cell.getElementsByTagNameNS(NS, "t").item(0).getTextContent());
                    }
                    result.add(values);
                }
                return result;
            }
        }
        throw new AssertionError("Missing XLSX worksheet");
    }
}
