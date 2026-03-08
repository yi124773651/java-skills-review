package new_feature;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.Date;
import java.util.TimeZone;

/**
 * Java 8 新日期时间 API (java.time) — 工作中最常用的新特性之一
 *
 * 面试核心考点：
 * 1. 为什么要替代 Date/Calendar？（线程安全、不可变、API设计）
 * 2. LocalDate / LocalTime / LocalDateTime / ZonedDateTime 的区别
 * 3. Instant 与时间戳的关系
 * 4. Duration vs Period 的区别
 * 5. DateTimeFormatter 线程安全（vs SimpleDateFormat 非线程安全）
 * 6. 新旧 API 互转
 *
 * 核心类一览：
 * ┌──────────────────────┬──────────────────────────────────────┐
 * │ 类名                 │ 说明                                 │
 * ├──────────────────────┼──────────────────────────────────────┤
 * │ LocalDate            │ 日期（年月日），无时区               │
 * │ LocalTime            │ 时间（时分秒），无时区               │
 * │ LocalDateTime        │ 日期+时间，无时区                    │
 * │ ZonedDateTime        │ 日期+时间+时区                       │
 * │ Instant              │ 时间戳（UTC纪元秒）                  │
 * │ Duration             │ 时间间隔（时分秒纳秒级）             │
 * │ Period               │ 日期间隔（年月日级）                 │
 * │ DateTimeFormatter    │ 线程安全的格式化/解析器              │
 * │ TemporalAdjusters    │ 日期调整器（如下周一、月末等）       │
 * └──────────────────────┴──────────────────────────────────────┘
 */
public class DateTimeDemo {

    public static void main(String[] args) {
        System.out.println("========== Java 8 新日期时间 API ==========\n");

        testWhyNewAPI();
        testLocalDate();
        testLocalTime();
        testLocalDateTime();
        testInstant();
        testDurationPeriod();
        testDateTimeFormatter();
        testTemporalAdjusters();
        testTimezone();
        testConversion();
        printSummary();
    }

    // ==================== 1. 为什么需要新 API ====================
    static void testWhyNewAPI() {
        System.out.println("--- 1. 旧 API 的问题 ---");

        System.out.println("  旧 API (Date/Calendar) 的致命缺陷：");
        System.out.println("  1. Date 是可变的（线程不安全）");
        System.out.println("  2. 月份从 0 开始（January = 0），年份从 1900 开始");
        System.out.println("  3. SimpleDateFormat 非线程安全（多线程格式化会出错）");
        System.out.println("  4. Date 同时表示日期和时间，职责不清");
        System.out.println("  5. 时区处理困难");
        System.out.println();

        // 旧 API 的坑
        Date oldDate = new Date(2024 - 1900, 0, 1); // 年份要减1900，月份从0开始
        System.out.println("  旧 API: new Date(124, 0, 1) = " + oldDate);

        // 新 API 清晰明了
        LocalDate newDate = LocalDate.of(2024, 1, 1);
        System.out.println("  新 API: LocalDate.of(2024, 1, 1) = " + newDate);

        System.out.println("  【面试要点】新 API 所有类都是不可变的、线程安全的");
        System.out.println();
    }

    // ==================== 2. LocalDate ====================
    static void testLocalDate() {
        System.out.println("--- 2. LocalDate（日期）---");

        LocalDate today = LocalDate.now();
        LocalDate birthday = LocalDate.of(1995, 6, 15);
        LocalDate parsed = LocalDate.parse("2024-03-15");

        System.out.println("  今天: " + today);
        System.out.println("  创建: " + birthday);
        System.out.println("  解析: " + parsed);

        // 获取信息
        System.out.println("  年: " + today.getYear());
        System.out.println("  月: " + today.getMonth() + " (" + today.getMonthValue() + ")");
        System.out.println("  日: " + today.getDayOfMonth());
        System.out.println("  星期: " + today.getDayOfWeek());
        System.out.println("  是否闰年: " + today.isLeapYear());

        // 日期计算（返回新对象，不可变！）
        System.out.println("  加7天: " + today.plusDays(7));
        System.out.println("  减1月: " + today.minusMonths(1));
        System.out.println("  加2年: " + today.plusYears(2));

        // 日期比较
        System.out.println("  isBefore: " + birthday.isBefore(today));
        System.out.println("  isAfter: " + today.isAfter(birthday));

        System.out.println();
    }

    // ==================== 3. LocalTime ====================
    static void testLocalTime() {
        System.out.println("--- 3. LocalTime（时间）---");

        LocalTime now = LocalTime.now();
        LocalTime specific = LocalTime.of(14, 30, 45);
        LocalTime parsed = LocalTime.parse("09:30:00");

        System.out.println("  现在: " + now);
        System.out.println("  创建: " + specific);
        System.out.println("  解析: " + parsed);

        System.out.println("  时: " + now.getHour());
        System.out.println("  分: " + now.getMinute());
        System.out.println("  秒: " + now.getSecond());

        System.out.println("  加2小时: " + now.plusHours(2));
        System.out.println("  减30分: " + now.minusMinutes(30));

        System.out.println();
    }

    // ==================== 4. LocalDateTime ====================
    static void testLocalDateTime() {
        System.out.println("--- 4. LocalDateTime（日期+时间）---");

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime specific = LocalDateTime.of(2024, 3, 15, 14, 30, 0);

        System.out.println("  现在: " + now);
        System.out.println("  创建: " + specific);

        // 拆分为 LocalDate 和 LocalTime
        LocalDate date = now.toLocalDate();
        LocalTime time = now.toLocalTime();
        System.out.println("  日期部分: " + date);
        System.out.println("  时间部分: " + time);

        // 合并
        LocalDateTime combined = LocalDateTime.of(date, time);
        System.out.println("  合并: " + combined);

        System.out.println("  【面试要点】LocalDateTime 不含时区信息，不能直接转时间戳");
        System.out.println();
    }

    // ==================== 5. Instant（时间戳）====================
    static void testInstant() {
        System.out.println("--- 5. Instant（时间戳 / 机器时间）---");

        Instant now = Instant.now();
        System.out.println("  当前 Instant: " + now);
        System.out.println("  纪元秒: " + now.getEpochSecond());
        System.out.println("  纳秒调整: " + now.getNano());
        System.out.println("  毫秒时间戳: " + now.toEpochMilli());

        // 从时间戳创建
        Instant fromMillis = Instant.ofEpochMilli(System.currentTimeMillis());
        Instant fromSeconds = Instant.ofEpochSecond(1700000000L);
        System.out.println("  从毫秒创建: " + fromMillis);
        System.out.println("  从秒创建: " + fromSeconds);

        // Instant 计算
        Instant later = now.plus(Duration.ofHours(8));
        System.out.println("  加8小时: " + later);

        // Instant → LocalDateTime 需要指定时区
        LocalDateTime ldt = LocalDateTime.ofInstant(now, ZoneId.systemDefault());
        System.out.println("  转 LocalDateTime: " + ldt);

        System.out.println("  【面试要点】Instant 是 UTC 时间点，用于存储和传输；LocalDateTime 用于展示");
        System.out.println("  【面试要点】数据库存时间推荐 Instant/时间戳，展示时转 LocalDateTime");
        System.out.println();
    }

    // ==================== 6. Duration vs Period ====================
    static void testDurationPeriod() {
        System.out.println("--- 6. Duration（时间间隔）vs Period（日期间隔）---");

        // Duration: 精确到纳秒的时间间隔
        Duration duration = Duration.ofHours(2).plusMinutes(30);
        System.out.println("  Duration 2小时30分: " + duration);
        System.out.println("  总秒数: " + duration.getSeconds());
        System.out.println("  总分钟: " + duration.toMinutes());

        // 两个时间之间的 Duration
        LocalTime t1 = LocalTime.of(9, 0);
        LocalTime t2 = LocalTime.of(17, 30);
        Duration workTime = Duration.between(t1, t2);
        System.out.println("  工作时长: " + workTime.toHours() + "小时" + (workTime.toMinutes() % 60) + "分");

        // Period: 日期间隔（年/月/日）
        LocalDate d1 = LocalDate.of(1995, 6, 15);
        LocalDate d2 = LocalDate.now();
        Period age = Period.between(d1, d2);
        System.out.println("  年龄: " + age.getYears() + "岁" + age.getMonths() + "月" + age.getDays() + "天");

        // ChronoUnit 计算精确天数
        long days = ChronoUnit.DAYS.between(d1, d2);
        System.out.println("  总天数: " + days + " 天");

        System.out.println("  【面试要点】Duration 用于时间（秒/纳秒级），Period 用于日期（年/月/日级）");
        System.out.println();
    }

    // ==================== 7. DateTimeFormatter ====================
    static void testDateTimeFormatter() {
        System.out.println("--- 7. DateTimeFormatter（线程安全的格式化器）---");

        LocalDateTime now = LocalDateTime.now();

        // 预定义格式
        System.out.println("  ISO_DATE_TIME: " + now.format(DateTimeFormatter.ISO_DATE_TIME));
        System.out.println("  ISO_DATE:      " + now.format(DateTimeFormatter.ISO_DATE));

        // 自定义格式
        DateTimeFormatter custom = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        System.out.println("  自定义格式:    " + now.format(custom));

        DateTimeFormatter chinese = DateTimeFormatter.ofPattern("yyyy年MM月dd日 HH时mm分ss秒");
        System.out.println("  中文格式:      " + now.format(chinese));

        // 解析
        LocalDateTime parsed = LocalDateTime.parse("2024-03-15 14:30:00", custom);
        System.out.println("  解析字符串:    " + parsed);

        // LocalDate 的格式化
        DateTimeFormatter dateOnly = DateTimeFormatter.ofPattern("yyyy/MM/dd");
        System.out.println("  日期格式化:    " + LocalDate.now().format(dateOnly));

        System.out.println("  【面试要点】DateTimeFormatter 是线程安全的，可以定义为 static final 常量");
        System.out.println("  【面试要点】SimpleDateFormat 非线程安全，多线程必须每次 new 或用 ThreadLocal");
        System.out.println();
    }

    // ==================== 8. TemporalAdjusters ====================
    static void testTemporalAdjusters() {
        System.out.println("--- 8. TemporalAdjusters（日期调整器）---");

        LocalDate today = LocalDate.now();

        System.out.println("  今天: " + today);
        System.out.println("  本月第一天: " + today.with(TemporalAdjusters.firstDayOfMonth()));
        System.out.println("  本月最后一天: " + today.with(TemporalAdjusters.lastDayOfMonth()));
        System.out.println("  下个月第一天: " + today.with(TemporalAdjusters.firstDayOfNextMonth()));
        System.out.println("  今年第一天: " + today.with(TemporalAdjusters.firstDayOfYear()));
        System.out.println("  下周一: " + today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)));
        System.out.println("  本月第2个周五: " + today.with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.FRIDAY)));

        // 自定义 TemporalAdjuster：下一个工作日
        LocalDate nextWorkDay = today.with(temporal -> {
            LocalDate d = LocalDate.from(temporal);
            return switch (d.getDayOfWeek()) {
                case FRIDAY -> d.plusDays(3);
                case SATURDAY -> d.plusDays(2);
                default -> d.plusDays(1);
            };
        });
        System.out.println("  下一个工作日: " + nextWorkDay);

        System.out.println("  【面试要点】TemporalAdjusters 工具类提供常用调整，也支持自定义");
        System.out.println();
    }

    // ==================== 9. 时区处理 ====================
    static void testTimezone() {
        System.out.println("--- 9. 时区处理 ---");

        // ZoneId: 获取可用时区
        System.out.println("  系统默认时区: " + ZoneId.systemDefault());
        System.out.println("  可用时区数量: " + ZoneId.getAvailableZoneIds().size());

        // ZonedDateTime: 带时区的日期时间
        ZonedDateTime shanghaiNow = ZonedDateTime.now(ZoneId.of("Asia/Shanghai"));
        ZonedDateTime tokyoNow = ZonedDateTime.now(ZoneId.of("Asia/Tokyo"));
        ZonedDateTime londonNow = ZonedDateTime.now(ZoneId.of("Europe/London"));

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss Z");
        System.out.println("  上海: " + shanghaiNow.format(fmt));
        System.out.println("  东京: " + tokyoNow.format(fmt));
        System.out.println("  伦敦: " + londonNow.format(fmt));

        // 时区转换
        ZonedDateTime converted = shanghaiNow.withZoneSameInstant(ZoneId.of("America/New_York"));
        System.out.println("  上海 → 纽约: " + converted.format(fmt));

        // ZoneOffset: 固定偏移量
        OffsetDateTime odt = OffsetDateTime.now(ZoneOffset.of("+08:00"));
        System.out.println("  OffsetDateTime +08:00: " + odt);

        System.out.println("  【面试要点】ZonedDateTime 处理夏令时，OffsetDateTime 固定偏移");
        System.out.println("  【面试要点】跨时区系统建议用 UTC 存储，展示时转用户时区");
        System.out.println();
    }

    // ==================== 10. 新旧 API 互转 ====================
    static void testConversion() {
        System.out.println("--- 10. 新旧 API 互转 ---");

        // Date → Instant → LocalDateTime
        Date oldDate = new Date();
        Instant instant = oldDate.toInstant();
        LocalDateTime ldt = LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
        System.out.println("  Date → LocalDateTime: " + ldt);

        // LocalDateTime → Instant → Date
        Instant backToInstant = ldt.atZone(ZoneId.systemDefault()).toInstant();
        Date backToDate = Date.from(backToInstant);
        System.out.println("  LocalDateTime → Date: " + backToDate);

        // Calendar → Instant
        java.util.Calendar cal = java.util.Calendar.getInstance();
        Instant fromCal = cal.toInstant();
        System.out.println("  Calendar → Instant: " + fromCal);

        // TimeZone → ZoneId
        ZoneId zoneId = TimeZone.getDefault().toZoneId();
        System.out.println("  TimeZone → ZoneId: " + zoneId);

        // 时间戳互转
        long timestamp = System.currentTimeMillis();
        LocalDateTime fromTs = LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault());
        long backToTs = fromTs.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        System.out.println("  时间戳 → LocalDateTime → 时间戳: " + timestamp + " → " + fromTs + " → " + backToTs);

        System.out.println("  【面试要点】Date ↔ Instant 是桥梁，LocalDateTime 需要通过时区才能转 Instant");
        System.out.println();
    }

    // ==================== 面试总结 ====================
    static void printSummary() {
        System.out.println("========== 面试高频问题总结 ==========");
        System.out.println();
        System.out.println("Q1: 为什么用 java.time 替代 Date/Calendar？");
        System.out.println("A1: 旧API的问题：Date可变（线程不安全）、月份从0开始易出错、");
        System.out.println("    SimpleDateFormat非线程安全。新API不可变、线程安全、API设计清晰。");
        System.out.println();
        System.out.println("Q2: LocalDateTime 和 Instant 有什么区别？");
        System.out.println("A2: LocalDateTime 是人类可读的日期时间，不含时区，适合展示；");
        System.out.println("    Instant 是机器时间（UTC纪元秒），适合存储和传输。");
        System.out.println("    两者转换需要指定 ZoneId。");
        System.out.println();
        System.out.println("Q3: Duration 和 Period 有什么区别？");
        System.out.println("A3: Duration 表示精确时间差（秒/纳秒级），用于 LocalTime/Instant；");
        System.out.println("    Period 表示日期差（年/月/日级），用于 LocalDate。");
        System.out.println();
        System.out.println("Q4: DateTimeFormatter 比 SimpleDateFormat 好在哪里？");
        System.out.println("A4: DateTimeFormatter 是不可变、线程安全的，可定义为 static final 常量；");
        System.out.println("    SimpleDateFormat 非线程安全，多线程环境下需额外处理（ThreadLocal 或每次 new）。");
    }
}
