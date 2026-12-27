package com.lingxiao.modules.ec.service;

import com.lingxiao.common.core.enums.ErrorCode;
import com.lingxiao.common.core.exception.ServiceException;
import com.lingxiao.modules.ec.dto.CustomerRequest;
import com.lingxiao.modules.ec.dto.EcOption;
import com.lingxiao.modules.ec.dto.WorkOrderRequest;
import com.lingxiao.modules.ec.entity.EcCustomer;
import com.lingxiao.modules.ec.entity.EcProduct;
import com.lingxiao.modules.ec.entity.EcShop;
import com.lingxiao.modules.ec.entity.EcTaskType;
import com.lingxiao.modules.ec.util.EcJson;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.function.Consumer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 电商模块 Excel 导入导出（.xlsx / .xls，Apache POI）。
 *
 * <p>规则：</p>
 * <ul>
 *   <li>导出：当前筛选条件下的全部数据，不分页。</li>
 *   <li>模板：表头 + 一行黄色示例，示例行不会被导入。</li>
 *   <li>导入：先整批校验，有任何一行出错就整批不写入；错误精确到行号。</li>
 *   <li>列的顺序可以调整，按表头文字匹配；必填列缺失时报错。</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lx.module.modules.ec.enabled", havingValue = "true")
public class EcExcelService {

    /** 模板示例行的标记：第一列等于它时跳过。 */
    static final String EXAMPLE_MARK = "示例（请删除本行）";

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String DICT_STATUS = "ec_order_status";
    private static final String DICT_PRIORITY = "ec_order_priority";

    private final EcProductService productService;
    private final EcShopService shopService;
    private final EcTaskTypeService taskTypeService;
    private final EcCustomerService customerService;
    private final EcWorkOrderService orderService;
    private final EcLookupService lookupService;

    /** 导入结果。 */
    @Data
    public static class ImportResult {
        /** 读取到的数据行数（不含表头和示例行） */
        private int total;
        /** 成功写入的条数；有错误时为 0 */
        private int success;
        /** 错误清单，形如「第 5 行：产品编码已存在」 */
        private List<String> errors = new ArrayList<>();
    }

    // =====================================================================
    // 产品
    // =====================================================================

    private static final String[] PRODUCT_HEADERS = {
            "产品编码", "产品名称", "规格", "文号", "厂家", "零售价", "销售最低价", "销售最高价", "是否启用", "备注"};
    private static final String[] PRODUCT_EXAMPLE = {
            EXAMPLE_MARK, "示例商品", "红色 / 大号", "XH-001", "示例厂家", "19.90", "16.00", "29.90", "是",
            "示例行，导入前请删除"};

    public ResponseEntity<byte[]> exportProducts(String productCode, String productName, String factory, String status) {
        List<EcProduct> rows = productService.listAll(productCode, productName, factory, status);
        Workbook wb = new XSSFWorkbook();
        Styles styles = new Styles(wb);
        Sheet sheet = wb.createSheet("产品");
        writeRow(sheet, 0, PRODUCT_HEADERS, styles.head, styles.head);
        int r = 1;
        for (EcProduct row : rows) {
            writeRow(sheet, r++, new Object[]{
                    row.getProductCode(), row.getProductName(), row.getSpec(), row.getArticleNo(), row.getFactory(),
                    row.getRetailPrice(), row.getMinPrice(), row.getMaxPrice(),
                    EcLookupService.STATUS_ENABLED.equals(row.getStatus()) ? "是" : "否", row.getRemark()},
                    styles);
        }
        fitColumns(sheet, PRODUCT_HEADERS.length);
        return download(wb, "产品_" + LocalDate.now().format(DATE) + ".xlsx");
    }

    public ResponseEntity<byte[]> productTemplate() {
        return template("产品", PRODUCT_HEADERS, PRODUCT_EXAMPLE);
    }

    @Transactional(rollbackFor = Exception.class)
    public ImportResult importProducts(MultipartFile file) {
        List<SheetRow> rows = read(file, "产品编码", "产品名称");
        ImportResult result = new ImportResult();
        result.setTotal(rows.size());
        Map<String, EcProduct> existing = productService.mapByCode();
        Set<String> codes = new HashSet<>();
        List<EcProduct> pending = new ArrayList<>();
        for (SheetRow row : rows) {
            String code = row.get("产品编码");
            String name = row.get("产品名称");
            if (existing.containsKey(code) || !codes.add(code)) {
                row.error("产品编码「" + code + "」已存在");
            }
            BigDecimal retail = row.price("零售价");
            BigDecimal min = row.price("销售最低价");
            BigDecimal max = row.price("销售最高价");
            if (min != null && max != null && min.compareTo(max) > 0) {
                row.error("销售最低价不能高于销售最高价");
            }
            String enabled = row.yesNo("是否启用");
            if (row.hasErrors()) {
                result.getErrors().addAll(row.errors);
                continue;
            }
            EcProduct product = new EcProduct();
            product.setProductCode(code);
            product.setProductName(name);
            product.setSpec(row.text("规格"));
            product.setArticleNo(row.text("文号"));
            product.setFactory(row.text("厂家"));
            product.setRetailPrice(retail);
            product.setMinPrice(min);
            product.setMaxPrice(max);
            product.setStatus(enabled);
            product.setRemark(row.text("备注"));
            product.setCreateBy(EcShopService.currentUserId());
            pending.add(product);
        }
        return finish(result, pending, productService::insertBatch);
    }

    // =====================================================================
    // 客户
    // =====================================================================

    private static final String[] CUSTOMER_HEADERS = {
            "店铺", "平台", "旺旺号", "联系方式", "区域", "关联产品", "复购次数", "付款日期", "备注", "真实联系方式"};
    private static final String[] CUSTOMER_EXAMPLE = {
            EXAMPLE_MARK, "淘宝", "示例旺旺", "13800000000", "华东", "示例-001,示例-002", "3", "2026-01-15",
            "示例行，导入前请删除", "微信：example"};

    public ResponseEntity<byte[]> exportCustomers(Long shopId, String wangwang, String region) {
        List<CustomerRequest> rows = customerService.listAll(shopId, wangwang, region);
        Map<Long, String> codeMap = productCodeMap();
        Map<String, String> platformLabels = labelMap("ec_platform");
        Workbook wb = new XSSFWorkbook();
        Styles styles = new Styles(wb);
        Sheet sheet = wb.createSheet("客户");
        writeRow(sheet, 0, CUSTOMER_HEADERS, styles.head, styles.head);
        int r = 1;
        for (CustomerRequest row : rows) {
            StringBuilder codes = new StringBuilder();
            for (Long productId : EcJson.<Long>orEmpty(row.getProductIds())) {
                if (codes.length() > 0) {
                    codes.append(',');
                }
                codes.append(codeMap.getOrDefault(productId, String.valueOf(productId)));
            }
            writeRow(sheet, r++, new Object[]{
                    row.getShopName(), platformLabels.getOrDefault(row.getShopPlatform(), row.getShopPlatform()),
                    row.getWangwang(), row.getContact(), row.getRegion(), codes.toString(),
                    row.getRepurchaseCount(), row.getPayDate() == null ? null : row.getPayDate().toString(),
                    row.getRemark(), row.getRealContact()}, styles);
        }
        fitColumns(sheet, CUSTOMER_HEADERS.length);
        return download(wb, "客户_" + LocalDate.now().format(DATE) + ".xlsx");
    }

    public ResponseEntity<byte[]> customerTemplate() {
        return template("客户", CUSTOMER_HEADERS, CUSTOMER_EXAMPLE);
    }

    @Transactional(rollbackFor = Exception.class)
    public ImportResult importCustomers(MultipartFile file) {
        List<SheetRow> rows = read(file, "店铺");
        ImportResult result = new ImportResult();
        result.setTotal(rows.size());
        Map<String, List<EcShop>> shopsByName = shopMapByName();
        Map<String, String> platformCodes = platformCodeMap();
        Map<String, EcProduct> products = productService.mapByCode();
        List<EcCustomer> pending = new ArrayList<>();
        for (SheetRow row : rows) {
            EcShop shop = resolveShop(row, shopsByName, platformCodes);
            if (shop != null && !EcLookupService.STATUS_ENABLED.equals(shop.getStatus())) {
                row.error("店铺「" + shop.getShopName() + "」已停用");
            }
            List<Long> productIds = new ArrayList<>();
            for (String code : row.split("关联产品")) {
                EcProduct product = products.get(code);
                if (product == null) {
                    row.error("关联产品「" + code + "」不存在");
                } else if (!productIds.contains(product.getProductId())) {
                    productIds.add(product.getProductId());
                }
            }
            Integer count = row.integer("复购次数");
            if (count != null && count < 0) {
                row.error("复购次数不能为负数");
            }
            LocalDate payDate = row.date("付款日期");
            if (row.hasErrors()) {
                result.getErrors().addAll(row.errors);
                continue;
            }
            EcCustomer customer = new EcCustomer();
            customer.setShopId(shop.getShopId());
            customer.setWangwang(row.text("旺旺号"));
            customer.setContact(row.text("联系方式"));
            customer.setRegion(row.text("区域"));
            customer.setProductIds(EcJson.writeList(productIds));
            customer.setRepurchaseCount(count == null ? 0 : count);
            customer.setPayDate(payDate);
            customer.setRealContact(row.text("真实联系方式"));
            customer.setRemark(row.text("备注"));
            customer.setCreateBy(EcShopService.currentUserId());
            pending.add(customer);
        }
        return finish(result, pending, customerService::insertBatch);
    }

    // =====================================================================
    // 工单
    // =====================================================================

    private static final String[] ORDER_HEADERS = {
            "店铺", "平台", "产品编码", "链接", "项目内容", "执行内容", "执行状态", "优先级", "截止日期", "责任人", "备注"};
    private static final String[] ORDER_EXAMPLE = {
            EXAMPLE_MARK, "淘宝", "示例-001", "https://item.example.com/1", "图片优化", "主图换成白底图", "待处理", "中",
            "2026-12-31", "zhangsan", "示例行，导入前请删除"};

    public ResponseEntity<byte[]> exportWorkOrders(Long shopId, Long productId, Long typeId, String status,
                                                   List<String> statusList, String priority, Long assigneeId,
                                                   LocalDate dueBegin, LocalDate dueEnd) {
        List<WorkOrderRequest> rows = orderService.listAll(shopId, productId, typeId, status, statusList, priority,
                assigneeId, dueBegin, dueEnd);
        Map<String, String> statusLabels = labelMap(DICT_STATUS);
        Map<String, String> priorityLabels = labelMap(DICT_PRIORITY);
        Map<String, String> platformLabels = labelMap("ec_platform");
        Workbook wb = new XSSFWorkbook();
        Styles styles = new Styles(wb);
        Sheet sheet = wb.createSheet("工单");
        writeRow(sheet, 0, ORDER_HEADERS, styles.head, styles.head);
        int r = 1;
        for (WorkOrderRequest row : rows) {
            writeRow(sheet, r++, new Object[]{
                    row.getShopName(), platformLabels.getOrDefault(row.getShopPlatform(), row.getShopPlatform()),
                    row.getProductCode(), row.getLink(), row.getTypeName(), row.getContent(),
                    statusLabels.getOrDefault(row.getStatus(), row.getStatus()),
                    priorityLabels.getOrDefault(row.getPriority(), row.getPriority()),
                    row.getDueDate() == null ? null : row.getDueDate().toString(),
                    row.getAssigneeName(), row.getRemark()}, styles);
        }
        fitColumns(sheet, ORDER_HEADERS.length);
        return download(wb, "工单_" + LocalDate.now().format(DATE) + ".xlsx");
    }

    public ResponseEntity<byte[]> workOrderTemplate() {
        return template("工单", ORDER_HEADERS, ORDER_EXAMPLE);
    }

    @Transactional(rollbackFor = Exception.class)
    public ImportResult importWorkOrders(MultipartFile file) {
        List<SheetRow> rows = read(file, "店铺", "产品编码", "项目内容");
        ImportResult result = new ImportResult();
        result.setTotal(rows.size());
        Map<String, List<EcShop>> shopsByName = shopMapByName();
        Map<String, String> platformCodes = platformCodeMap();
        Map<String, EcProduct> products = productService.mapByCode();
        Map<String, EcTaskType> types = taskTypeService.mapByName();
        Map<String, Long> users = userNameMap();
        Map<String, String> statusValues = valueMap(DICT_STATUS);
        Map<String, String> priorityValues = valueMap(DICT_PRIORITY);
        List<WorkOrderRequest> pending = new ArrayList<>();
        for (SheetRow row : rows) {
            EcShop shop = resolveShop(row, shopsByName, platformCodes);
            if (shop != null && !EcLookupService.STATUS_ENABLED.equals(shop.getStatus())) {
                row.error("店铺「" + shop.getShopName() + "」已停用");
            }
            EcProduct product = products.get(row.get("产品编码"));
            if (product == null) {
                row.error("产品编码「" + row.get("产品编码") + "」不存在");
            } else if (!EcLookupService.STATUS_ENABLED.equals(product.getStatus())) {
                row.error("产品「" + product.getProductName() + "」已停用");
            }
            EcTaskType type = types.get(row.get("项目内容"));
            if (type == null) {
                row.error("项目内容「" + row.get("项目内容") + "」不是已有的任务类型");
            } else if (!EcLookupService.STATUS_ENABLED.equals(type.getStatus())) {
                row.error("任务类型「" + type.getTypeName() + "」已停用");
            }
            String statusLabel = row.defaultText("执行状态", "待处理");
            String status = statusValues.get(statusLabel);
            if (status == null) {
                row.error("执行状态「" + statusLabel + "」无法识别，可选：待处理、正在处理、处理完成");
            }
            String priorityLabel = row.defaultText("优先级", "中");
            String priority = priorityValues.get(priorityLabel);
            if (priority == null) {
                row.error("优先级「" + priorityLabel + "」无法识别，可选：低、中、高、紧急");
            }
            LocalDate dueDate = row.date("截止日期");
            Long assigneeId = null;
            String assignee = row.text("责任人");
            if (assignee != null) {
                assigneeId = users.get(assignee);
                if (assigneeId == null) {
                    row.error("责任人「" + assignee + "」不是启用的后台用户（填写用户名或昵称）");
                }
            }
            if (row.hasErrors()) {
                result.getErrors().addAll(row.errors);
                continue;
            }
            WorkOrderRequest order = new WorkOrderRequest();
            order.setShopId(shop.getShopId());
            order.setProductId(product.getProductId());
            order.setTypeId(type.getTypeId());
            order.setLink(row.text("链接"));
            order.setContent(row.text("执行内容"));
            order.setStatus(status);
            order.setPriority(priority);
            order.setDueDate(dueDate);
            order.setAssigneeId(assigneeId);
            order.setRemark(row.text("备注"));
            pending.add(order);
        }
        if (!result.getErrors().isEmpty()) {
            return result;
        }
        for (WorkOrderRequest order : pending) {
            orderService.create(order);
        }
        result.setSuccess(pending.size());
        return result;
    }

    // =====================================================================
    // 导入收尾与查找表
    // =====================================================================

    private <T> ImportResult finish(ImportResult result, List<T> pending, Consumer<List<T>> saver) {
        if (!result.getErrors().isEmpty()) {
            return result;
        }
        saver.accept(pending);
        result.setSuccess(pending.size());
        return result;
    }

    private Map<Long, String> productCodeMap() {
        Map<Long, String> map = new HashMap<>();
        for (EcProduct product : productService.mapByCode().values()) {
            map.put(product.getProductId(), product.getProductCode());
        }
        return map;
    }

    private Map<String, List<EcShop>> shopMapByName() {
        Map<String, List<EcShop>> map = new HashMap<>();
        for (EcShop shop : shopService.listAll()) {
            map.computeIfAbsent(shop.getShopName(), key -> new ArrayList<>()).add(shop);
        }
        return map;
    }

    /** 平台列兼容字典标签（淘宝）和字典值（taobao）。 */
    private Map<String, String> platformCodeMap() {
        Map<String, String> map = new HashMap<>();
        for (EcOption option : lookupService.dict("ec_platform")) {
            map.put(option.getLabel(), option.getCode());
            map.put(option.getCode(), option.getCode());
        }
        return map;
    }

    /** 按店铺名匹配；同名跨平台时用平台列区分，旧模板未填平台且只有一条时也能匹配。 */
    private EcShop resolveShop(SheetRow row, Map<String, List<EcShop>> shopsByName,
                               Map<String, String> platformCodes) {
        String name = row.get("店铺");
        List<EcShop> candidates = shopsByName.get(name);
        if (candidates == null || candidates.isEmpty()) {
            row.error("店铺「" + name + "」不存在");
            return null;
        }
        String platformText = row.text("平台");
        if (platformText == null) {
            if (candidates.size() > 1) {
                row.error("店铺「" + name + "」存在多个平台，请填写平台");
                return null;
            }
            return candidates.get(0);
        }
        String platform = platformCodes.get(platformText);
        if (platform == null) {
            row.error("平台「" + platformText + "」无法识别，请填写字典中的平台名称");
            return null;
        }
        List<EcShop> matched = new ArrayList<>();
        for (EcShop shop : candidates) {
            if (platform.equals(shop.getPlatform())) {
                matched.add(shop);
            }
        }
        if (matched.isEmpty()) {
            row.error("平台「" + platformText + "」下没有店铺「" + name + "」");
            return null;
        }
        if (matched.size() > 1) {
            row.error("店铺「" + name + "」存在多条重复记录，请先整理店铺");
            return null;
        }
        return matched.get(0);
    }

    /** 昵称和用户名都能匹配到用户。 */
    private Map<String, Long> userNameMap() {
        Map<String, Long> map = new HashMap<>();
        for (EcOption option : lookupService.userOptions()) {
            map.put(option.getLabel(), option.getId());
            if (option.getSub() != null) {
                map.put(option.getSub(), option.getId());
            }
        }
        return map;
    }

    /** 字典值 → 标签，导出用。 */
    private Map<String, String> labelMap(String dictType) {
        Map<String, String> map = new HashMap<>();
        for (EcOption option : lookupService.dict(dictType)) {
            map.put(option.getCode(), option.getLabel());
        }
        return map;
    }

    /** 字典标签 → 值，导入用。 */
    private Map<String, String> valueMap(String dictType) {
        Map<String, String> map = new HashMap<>();
        for (EcOption option : lookupService.dict(dictType)) {
            map.put(option.getLabel(), option.getCode());
        }
        return map;
    }

    // =====================================================================
    // 文件读写
    // =====================================================================

    /** 一行数据：列名 → 单元格文本，带行号和本行的错误。 */
    private static class SheetRow {
        final int line;
        final Map<String, String> data;
        final List<String> errors = new ArrayList<>();

        SheetRow(int line, Map<String, String> data) {
            this.line = line;
            this.data = data;
        }

        String get(String column) {
            String value = data.get(column);
            return value == null ? "" : value.trim();
        }

        /** 去掉首尾空格，空串转 null。 */
        String text(String column) {
            String value = get(column);
            return value.isEmpty() ? null : value;
        }

        String defaultText(String column, String defaultValue) {
            String value = text(column);
            return value == null ? defaultValue : value;
        }

        void error(String message) {
            errors.add("第 " + line + " 行：" + message);
        }

        boolean hasErrors() {
            return !errors.isEmpty();
        }

        BigDecimal price(String column) {
            String value = text(column);
            if (value == null) {
                return null;
            }
            try {
                BigDecimal price = new BigDecimal(value.replace(",", ""));
                if (price.compareTo(BigDecimal.ZERO) < 0) {
                    error(column + "不能为负数");
                    return null;
                }
                return price.setScale(2, BigDecimal.ROUND_HALF_UP);
            } catch (NumberFormatException e) {
                error(column + "「" + value + "」不是数字");
                return null;
            }
        }

        Integer integer(String column) {
            String value = text(column);
            if (value == null) {
                return null;
            }
            try {
                return Integer.valueOf(value.replace(",", ""));
            } catch (NumberFormatException e) {
                error(column + "「" + value + "」不是整数");
                return null;
            }
        }

        /** 接受 yyyy-MM-dd、yyyy/M/d、yyyy.M.d、yyyyMMdd。 */
        LocalDate date(String column) {
            String value = text(column);
            if (value == null) {
                return null;
            }
            String normalized = value.replace('/', '-').replace('.', '-');
            try {
                if (normalized.length() == 8 && normalized.indexOf('-') < 0) {
                    return LocalDate.parse(normalized, DateTimeFormatter.BASIC_ISO_DATE);
                }
                String[] parts = normalized.split("-");
                if (parts.length == 3) {
                    return LocalDate.of(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]),
                            Integer.parseInt(parts[2]));
                }
            } catch (Exception e) {
                // 落到下面的统一报错
            }
            error(column + "「" + value + "」不是日期，请填 2026-01-15 这样的格式");
            return null;
        }

        /** 是 → 0 启用，否 → 1 停用，空 → 启用。 */
        String yesNo(String column) {
            String value = defaultText(column, "是");
            if ("是".equals(value) || "1".equals(value) || "Y".equalsIgnoreCase(value)) {
                return EcLookupService.STATUS_ENABLED;
            }
            if ("否".equals(value) || "0".equals(value) || "N".equalsIgnoreCase(value)) {
                return "1";
            }
            error(column + "「" + value + "」无法识别，请填「是」或「否」");
            return null;
        }

        /** 多个编码用逗号分隔：支持英文逗号、中文逗号、顿号、分号。 */
        List<String> split(String column) {
            List<String> result = new ArrayList<>();
            String value = text(column);
            if (value == null) {
                return result;
            }
            for (String part : value.split("[,，、;；]")) {
                if (!part.trim().isEmpty() && !result.contains(part.trim())) {
                    result.add(part.trim());
                }
            }
            return result;
        }
    }

    /** 打开工作簿，按表头把每行映射成「列名 → 文本」。required 里任何一列缺失都报错。 */
    private List<SheetRow> read(MultipartFile file, String... required) {
        if (file == null || file.isEmpty()) {
            throw new ServiceException(ErrorCode.BAD_REQUEST, "请选择要导入的 Excel 文件");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (!name.endsWith(".xlsx") && !name.endsWith(".xls")) {
            throw new ServiceException(ErrorCode.BAD_REQUEST, "只支持 .xlsx 或 .xls 文件");
        }
        DataFormatter formatter = new DataFormatter();
        List<SheetRow> rows = new ArrayList<>();
        try (InputStream in = file.getInputStream(); Workbook wb = WorkbookFactory.create(in)) {
            Sheet sheet = wb.getSheetAt(0);
            Row head = sheet.getRow(0);
            if (head == null) {
                throw new ServiceException(ErrorCode.BAD_REQUEST, "第一行必须是表头");
            }
            // LinkedHashMap 保持列顺序，第一列即模板的示例标记列
            Map<String, Integer> index = new LinkedHashMap<>();
            for (int c = 0; c < head.getLastCellNum(); c++) {
                String title = text(head.getCell(c), formatter);
                if (!title.isEmpty()) {
                    index.put(title, c);
                }
            }
            List<String> missing = new ArrayList<>();
            for (String column : required) {
                if (!index.containsKey(column)) {
                    missing.add(column);
                }
            }
            if (!missing.isEmpty()) {
                throw new ServiceException(ErrorCode.BAD_REQUEST,
                        "缺少必填的列：" + String.join("、", missing) + "；请使用系统提供的模板");
            }
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                Map<String, String> data = new LinkedHashMap<>();
                boolean hasValue = false;
                for (Map.Entry<String, Integer> entry : index.entrySet()) {
                    String value = text(row.getCell(entry.getValue()), formatter);
                    data.put(entry.getKey(), value);
                    hasValue = hasValue || !value.isEmpty();
                }
                if (!hasValue || data.values().iterator().next().equals(EXAMPLE_MARK)) {
                    continue;
                }
                rows.add(new SheetRow(r + 1, data));
            }
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException(ErrorCode.BAD_REQUEST, "Excel 文件读取失败，请确认文件没有损坏");
        }
        if (rows.isEmpty()) {
            throw new ServiceException(ErrorCode.BAD_REQUEST, "文件里没有可导入的数据");
        }
        return rows;
    }

    private static String text(Cell cell, DataFormatter formatter) {
        if (cell == null) {
            return "";
        }
        String value = formatter.formatCellValue(cell);
        return value == null ? "" : value.trim();
    }

    private ResponseEntity<byte[]> template(String sheetName, String[] headers, String[] example) {
        Workbook wb = new XSSFWorkbook();
        Styles styles = new Styles(wb);
        CellStyle exampleStyle = wb.createCellStyle();
        exampleStyle.cloneStyleFrom(styles.data);
        exampleStyle.setFillForegroundColor(IndexedColors.LIGHT_YELLOW.getIndex());
        exampleStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        Sheet sheet = wb.createSheet(sheetName);
        writeRow(sheet, 0, headers, styles.head, styles.head);
        writeRow(sheet, 1, example, exampleStyle, exampleStyle);
        fitColumns(sheet, headers.length);
        return download(wb, sheetName + "导入模板.xlsx");
    }

    /** 表头：加粗、灰底、居中；数据：常规格式，文本不变样、数字右对齐。 */
    private static class Styles {
        final CellStyle head;
        final CellStyle data;
        final CellStyle price;

        Styles(Workbook wb) {
            Font font = wb.createFont();
            font.setBold(true);
            head = wb.createCellStyle();
            head.setFont(font);
            head.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            head.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            head.setAlignment(HorizontalAlignment.CENTER);

            data = wb.createCellStyle();
            price = wb.createCellStyle();
            price.setDataFormat(wb.createDataFormat().getFormat("0.00"));
        }
    }

    /** 写一行：BigDecimal 按两位小数写成数字，其他数字写成数字，其余按文本。 */
    private void writeRow(Sheet sheet, int rowIdx, Object[] values, CellStyle textStyle, CellStyle priceStyle) {
        Row row = sheet.getRow(rowIdx);
        if (row == null) {
            row = sheet.createRow(rowIdx);
        }
        for (int i = 0; i < values.length; i++) {
            Cell cell = row.createCell(i);
            Object value = values[i];
            if (value instanceof BigDecimal) {
                cell.setCellValue(((BigDecimal) value).doubleValue());
                cell.setCellStyle(priceStyle);
            } else if (value instanceof Number) {
                cell.setCellValue(((Number) value).doubleValue());
                cell.setCellStyle(textStyle);
            } else {
                if (value != null) {
                    cell.setCellValue(String.valueOf(value));
                }
                cell.setCellStyle(textStyle);
            }
        }
    }

    /** 写一行数据，价格列自动用价格样式。 */
    private void writeRow(Sheet sheet, int rowIdx, Object[] values, Styles styles) {
        writeRow(sheet, rowIdx, values, styles.data, styles.price);
    }

    /** 按内容设置列宽：中文按 2 个字符算，最窄 10、最宽 60，并冻结表头。 */
    private static void fitColumns(Sheet sheet, int columns) {
        DataFormatter formatter = new DataFormatter();
        for (int c = 0; c < columns; c++) {
            int width = 10;
            for (int r = 0; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                Cell cell = row == null ? null : row.getCell(c);
                String value = cell == null ? "" : formatter.formatCellValue(cell);
                int length = 0;
                for (char ch : value.toCharArray()) {
                    length += ch > 0x7F ? 2 : 1;
                }
                width = Math.max(width, Math.min(length + 4, 60));
            }
            sheet.setColumnWidth(c, width * 256);
        }
        sheet.createFreezePane(0, 1);
    }

    private ResponseEntity<byte[]> download(Workbook wb, String fileName) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            wb.close();
            String encoded = URLEncoder.encode(fileName, "UTF-8").replace("+", "%20");
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                    .body(out.toByteArray());
        } catch (IOException e) {
            throw new ServiceException(ErrorCode.FAIL, "生成 Excel 文件失败");
        }
    }
}
