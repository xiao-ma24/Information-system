package cn.faculty;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

final class CourseRoster {
    static final String BATCH = "COURSE-20261124";
    static final String ROOT = "000000";
    static final LocalDate SAMPLE_DATE = LocalDate.of(2026, 11, 24);
    static final String ASSESS_YEAR = "2025";

    record Unit(String id, String name, String parent, String post) {}

    private static final List<Unit> UNITS = new ArrayList<>();

    static {
        division(31, "教务处", "02", "学籍管理科", "06", "专业建设科", "07", "教学运行与排课科", "07", "选课与成绩管理科", "08");
        division(32, "人事处", "09", "人才招聘与聘用科", "09", "师资发展科", "09", "考核与档案科", "09", "薪酬联络科", "09");
        division(33, "财务处", "10", "会计核算科", "10", "预算管理科", "10", "工资发放科", "10", "财务结算科", "10");
        division(34, "学生工作处", "02", "辅导员工作办公室", "05", "学生事务中心", "05", "学风建设科", "05", "生涯发展指导中心", "05");
        division(35, "校团委", "11", "学生社团指导中心", "11", "校园文化活动部", "11", "青年志愿服务部", "11", "实践育人工作部", "11");
        division(36, "国有资产管理处", "12", "固定资产登记科", "12", "资产清查与调拨科", "12", "仪器设备管理科", "12", "资产处置科", "12");
        division(37, "采购与物资中心", "13", "采购执行科", "13", "物资仓储科", "13", "物资发放科", "13", "采购验收科", "13");
        division(38, "实验教学中心", "14", "基础实验室", "14", "工程训练实验室", "14", "仪器检测实验室", "14", "实验室安全办公室", "14");
        division(39, "科学技术研究院", "15", "项目管理科", "15", "成果转化科", "15", "科研平台管理科", "15", "科研综合办公室", "15");
        division(40, "图书馆", "16", "文献资源部", "16", "读者服务部", "16", "数字资源部", "16", "信息咨询部", "16");
        division(41, "校医院", "17", "全科门诊", "17", "护理部", "18", "医学检验科", "19", "医学影像科", "19");
        division(42, "研究生院", "20", "研究生招生办公室", "20", "培养办公室", "20", "学位管理办公室", "20", "研究生事务办公室", "20");
        division(43, "后勤保障处", "02", "设施维修中心", "21", "餐饮服务中心", "22", "学生公寓服务中心", "23", "运行调度与保障科", "21");
        division(44, "国际合作与交流处", "24", "外事审批科", "24", "国际合作科", "24", "出访联络办公室", "24", "外籍教师服务办公室", "24");
        division(45, "外国语学院", "02", "大学英语教学部", "25", "英语系", "01", "亚欧语言系", "25", "语言实验教学中心", "03");
        division(46, "信息化建设与管理处", "26", "数据库管理科", "26", "应用运维中心", "26", "校园网络运行科", "26", "数据治理办公室", "26");
        division(47, "经济管理学院", "02", "工商管理系", "01", "信息管理系", "01", "会计与财务系", "01", "管理科学实验中心", "03");
        division(48, "工程技术学院", "02", "自动化系", "01", "机械工程系", "01", "工程实践中心", "14", "教学管理办公室", "03");
        division(49, "基础科学学院", "02", "数学系", "01", "物理系", "01", "公共基础课程中心", "01", "教学实验中心", "03");
        division(50, "工程材料研究院", "04", "先进材料研究所", "04", "材料制备研究所", "04", "材料检测中心", "14", "科研支持办公室", "03");
    }

    private static void division(int code, String name, String post, String... sections) {
        String id = code + "0000";
        UNITS.add(new Unit(id, name, ROOT, post));
        for (int index = 0; index < sections.length; index += 2) {
            UNITS.add(new Unit(code + "0" + (index / 2 + 1) + "00", sections[index], id, sections[index + 1]));
        }
    }

    static List<Unit> units() {
        return List.copyOf(UNITS);
    }

    record Staff(int number, String name, String org, String post, String teacherType, String level,
                 String title, String education, LocalDate work, LocalDate entry, LocalDate birth,
                 String phone, String role, String movement) {
        String code() { return String.format(Locale.ROOT, "%03d", number); }
        String token() { return "DEMO-CD20261124" + code(); }
    }

    private static final List<String> SURNAMES = List.of("安","卞","柴","岑","车","戴","樊","葛","顾","郝","霍","简",
        "景","蓝","雷","骆","孟","莫","倪","庞","蒲","任","邵","苏","谭","万","项","辛","尹","岳","翟","庄");
    private static final List<String> GIVEN = List.of("允棠","嘉澄","景初","若宁","舒衡","礼舟","映乔","开远","静霁","怀瑾",
        "微岚","之晴","明岳","锦宜","修桐","思禾","雨桥","云知","清屿","秉诚","博昀","舒遥","予松","晨曦","恺言");
    private static final List<String> OVERSEAS = List.of("艾琳·温德尔","迈洛·科兰","诺娅·贝利安","伊万·林登");

    static List<Staff> staff() {
        var list = new ArrayList<Staff>();
        var byPost = new LinkedHashMap<String, List<Unit>>();
        int foreign = 0;
        for (var unit : units()) {
            byPost.computeIfAbsent(unit.post(), ignored -> new ArrayList<>()).add(unit);
            String role = switch (unit.id()) {
                case "320000", "320100" -> "HR";
                case "310100", "410100", "430100", "450100", "470200", "500100" -> "DEPT";
                default -> ROOT.equals(unit.parent()) ? "COLLEG" : "EMP";
            };
            String name = "25".equals(unit.post()) ? OVERSEAS.get(foreign++) : null;
            add(list, unit, name, role, null);
            if ("310000".equals(unit.id())) {
                var school = new Unit(ROOT, "校级", null, "02");
                add(list, school, null, "LEAD", null);
                add(list, school, null, "LEAD", null);
                add(list, school, null, "COLLEG", null);
                add(list, school, null, "COLLEG", null);
            }
        }
        add(list, new Unit("440000", "国际合作与交流处", ROOT, "24"), null, "COLLEG", null);
        for (var entry : byPost.entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).toList()) {
            var choices = entry.getValue();
            for (int index = 0; index < 2; index++) {
                var unit = choices.get(index % choices.size());
                String movement = switch ((Integer.parseInt(unit.post()) * 2 + index) % 12) {
                    case 0 -> "POST";
                    case 1 -> "EXIT";
                    case 2 -> "RETIRE";
                    case 3 -> "EXTEND";
                    case 4 -> "REHIRE";
                    default -> null;
                };
                String name = "25".equals(unit.post()) ? OVERSEAS.get(foreign++) : null;
                add(list, unit, name, "EMP", movement);
            }
        }
        return list.stream().sorted(Comparator.comparing(Staff::entry).thenComparingInt(Staff::number)).toList();
    }

    private static void add(List<Staff> list, Unit unit, String name, String role, String movement) {
        int number = list.size() + 1;
        int post = Integer.parseInt(unit.post());
        String teacher = switch (post) {
            case 1 -> number % 3 == 0 ? "01" : "02";
            case 4 -> "03";
            case 25 -> "01";
            default -> null;
        };
        int year = movement != null ? 2003 + number % 14
            : number % 13 == 0 && role.equals("EMP") ? 2026 : 2004 + (number * 7) % 22;
        LocalDate entry = LocalDate.of(year, year == 2026 ? 1 : 2 + number % 8, 1 + number % 24);
        LocalDate work = entry.minusYears(number % 4);
        String edu = teacher == null ? (number % 4 == 0 ? "硕士" : number % 7 == 0 ? "大专" : "本科")
            : post == 4 || number % 3 == 0 ? "博士" : "硕士";
        int age = switch (edu) { case "博士" -> 29; case "硕士" -> 25; default -> 22; };
        LocalDate birth = "RETIRE".equals(movement) || "EXTEND".equals(movement)
            ? LocalDate.of(1965, 1 + number % 10, 1 + number % 25) : work.minusYears(age + number % 4).minusMonths(number % 10);
        String level = String.format(Locale.ROOT, "%02d%02d", teacher != null ? 1 : 2, 2 + number % 9);
        String title = teacher != null || List.of(14,17,18,19).contains(post)
            ? String.format(Locale.ROOT, "T%03d", 1 + number % 4) : null;
        String fullName = name == null ? SURNAMES.get((number * 7) % SURNAMES.size())
            + GIVEN.get((number * 11) % GIVEN.size()) : name;
        String phone = number % 9 == 0 ? null : String.format(Locale.ROOT, "000-0000-%04d", number);
        list.add(new Staff(number, fullName, unit.id(), unit.post(), teacher, level, title, edu, work, entry, birth, phone, role, movement));
    }

    private CourseRoster() {}
}
