package com.lingxiao.modules.ec.service;

import com.lingxiao.common.core.exception.ServiceException;
import com.lingxiao.modules.ec.dto.CustomerRequest;
import com.lingxiao.modules.ec.dto.EcOption;
import com.lingxiao.modules.ec.dto.WorkOrderRequest;
import com.lingxiao.modules.ec.entity.EcCustomer;
import com.lingxiao.modules.ec.entity.EcProduct;
import com.lingxiao.modules.ec.entity.EcShop;
import com.lingxiao.modules.ec.entity.EcTaskType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Excel 导入导出测试：整批校验、错误定位到行、示例行跳过、模板可用。
 *
 * <p>用 POI 在内存里生成工作簿，不依赖磁盘文件，也不连数据库。</p>
 */
@DisplayName("EcExcelService Excel 导入导出")
class EcExcelServiceTest {

    private EcProductService productService;
    private EcShopService shopService;
    private EcTaskTypeService taskTypeService;
    private EcCustomerService customerService;
    private EcWorkOrderService orderService;
    private EcLookupService lookupService;
    private EcExcelService service;

    @BeforeEach
    void setUp() {
        productService = mock(EcProductService.class);
        shopService = mock(EcShopService.class);
        taskTypeService = mock(EcTaskTypeService.class);
        customerService = mock(EcCustomerService.class);
        orderService = mock(EcWorkOrderService.class);
        lookupService = mock(EcLookupService.class);
        service = new EcExcelService(productService, shopService, taskTypeService, customerService, orderService,
                lookupService);

        when(productService.mapByCode()).thenReturn(new HashMap<String, EcProduct>());
        when(shopService.listAll()).thenReturn(Arrays.asList(shop(11L, "测试店铺", "taobao", "0")));
        when(lookupService.dict("ec_platform")).thenReturn(Arrays.asList(
                option("taobao", "淘宝"), option("tmall", "天猫")));
        EcTaskType type = new EcTaskType();
        type.setTypeId(13L);
        type.setTypeName("图片优化");
        type.setStatus("0");
        when(taskTypeService.mapByName()).thenReturn(map("图片优化", type));
        EcOption user = new EcOption();
        user.setId(1L);
        user.setLabel("管理员");
        user.setSub("admin");
        when(lookupService.userOptions()).thenReturn(Arrays.asList(user));
        when(lookupService.dict("ec_order_status")).thenReturn(Arrays.asList(
                option("0", "待处理"), option("1", "正在处理"), option("2", "处理完成")));
        when(lookupService.dict("ec_order_priority")).thenReturn(Arrays.asList(
                option("1", "低"), option("2", "中"), option("3", "高"), option("4", "紧急")));
    }

    /* ==================== 产品 ==================== */

    @Test
    @DisplayName("全部正确时整批写入，价格保留两位小数，空白的启用列按启用处理")
    void importsValidProducts() {
        MockMultipartFile file = workbook(new String[][]{
                {"产品编码", "产品名称", "规格", "文号", "厂家", "零售价", "销售最低价", "销售最高价", "是否启用", "备注"},
                {"CP-001", "产品一", "大号", "XH-01", "厂家A", "19.9", "16", "29.9", "是", ""},
                {"CP-002", "产品二", "", "", "", "", "", "", "", "第二行"},
        });

        EcExcelService.ImportResult result = service.importProducts(file);

        assertThat(result.getTotal()).isEqualTo(2);
        assertThat(result.getSuccess()).isEqualTo(2);
        assertThat(result.getErrors()).isEmpty();
        List<EcProduct> saved = savedProducts();
        assertThat(saved).hasSize(2);
        assertThat(saved.get(0).getRetailPrice()).isEqualByComparingTo(new BigDecimal("19.90"));
        assertThat(saved.get(0).getStatus()).isEqualTo("0");
        assertThat(saved.get(1).getStatus()).isEqualTo("0");
        assertThat(saved.get(1).getRetailPrice()).isNull();
    }

    @Test
    @DisplayName("有一行出错就整批不写入，错误精确到行号和原因")
    void writesNothingWhenAnyRowIsInvalid() {
        MockMultipartFile file = workbook(new String[][]{
                {"产品编码", "产品名称", "零售价", "销售最低价", "销售最高价"},
                {"CP-001", "产品一", "10", "", ""},
                {"CP-001", "产品一重复", "", "", ""},
                {"CP-003", "价格颠倒", "", "30", "20"},
                {"CP-004", "价格不是数字", "abc", "", ""},
        });

        EcExcelService.ImportResult result = service.importProducts(file);

        assertThat(result.getSuccess()).isZero();
        assertThat(result.getErrors()).hasSize(3);
        assertThat(result.getErrors().get(0)).contains("第 3 行").contains("已存在");
        assertThat(result.getErrors().get(1)).contains("第 4 行").contains("销售最低价不能高于销售最高价");
        assertThat(result.getErrors().get(2)).contains("第 5 行").contains("不是数字");
        verify(productService, never()).insertBatch(any());
    }

    @Test
    @DisplayName("模板里的黄色示例行不会被导入")
    void skipsExampleRowInTemplate() throws Exception {
        byte[] template = service.productTemplate().getBody();
        MockMultipartFile file = new MockMultipartFile("file", "template.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", template);

        ServiceException e = catchThrowableOfType(
                () -> service.importProducts(file), ServiceException.class);

        assertThat(e.getCode()).isEqualTo(1001);
        assertThat(e.getMessage()).contains("没有可导入的数据");
    }

    @Test
    @DisplayName("缺少必填列时提示使用系统模板")
    void rejectsMissingColumns() {
        MockMultipartFile file = workbook(new String[][]{{"产品名称"}, {"只有名称"}});

        ServiceException e = catchThrowableOfType(
                () -> service.importProducts(file), ServiceException.class);

        assertThat(e.getCode()).isEqualTo(1001);
        assertThat(e.getMessage()).contains("产品编码");
    }

    @Test
    @DisplayName("非 Excel 文件和空文件被拒绝")
    void rejectsNonExcelFile() {
        MockMultipartFile text = new MockMultipartFile("file", "a.txt", "text/plain", "hello".getBytes());
        MockMultipartFile empty = new MockMultipartFile("file", "a.xlsx",
                "application/octet-stream", new byte[0]);

        assertThat(catchThrowableOfType(() -> service.importProducts(text), ServiceException.class).getMessage())
                .contains("只支持");
        assertThat(catchThrowableOfType(() -> service.importProducts(empty), ServiceException.class).getMessage())
                .contains("请选择");
    }

    @Test
    @DisplayName("导出：表头与数据行完整，状态显示为是 / 否")
    void exportsProducts() throws Exception {
        EcProduct product = new EcProduct();
        product.setProductCode("CP-001");
        product.setProductName("产品一");
        product.setRetailPrice(new BigDecimal("19.90"));
        product.setStatus("0");
        when(productService.listAll(null, null, null, null)).thenReturn(Arrays.asList(product));

        byte[] bytes = service.exportProducts(null, null, null, null).getBody();

        Workbook wb = WorkbookFactory.create(new java.io.ByteArrayInputStream(bytes));
        Sheet sheet = wb.getSheetAt(0);
        assertThat(cell(sheet, 0, 0)).isEqualTo("产品编码");
        assertThat(cell(sheet, 0, 8)).isEqualTo("是否启用");
        assertThat(cell(sheet, 1, 0)).isEqualTo("CP-001");
        assertThat(cell(sheet, 1, 5)).isEqualTo("19.9");
        assertThat(cell(sheet, 1, 8)).isEqualTo("是");
        assertThat(sheet.getLastRowNum()).isEqualTo(1);
        wb.close();
    }

    /* ==================== 客户 ==================== */

    @Test
    @DisplayName("客户导入：按编码关联产品，停用的店铺报错")
    void importsCustomers() {
        when(productService.mapByCode()).thenReturn(map("CP-001", product(1L, "CP-001")));
        MockMultipartFile ok = workbook(new String[][]{
                {"店铺", "旺旺号", "区域", "关联产品", "复购次数", "付款日期", "真实联系方式"},
                {"测试店铺", "ww01", "华东", "CP-001，CP-001", "3", "2026/1/15", "微信 a"},
        });

        EcExcelService.ImportResult result = service.importCustomers(ok);

        assertThat(result.getSuccess()).isEqualTo(1);
        ArgumentCaptor<List<EcCustomer>> captor = listCaptor();
        verify(customerService).insertBatch(captor.capture());
        EcCustomer customer = captor.getValue().get(0);
        assertThat(customer.getShopId()).isEqualTo(11L);
        assertThat(customer.getProductIds()).isEqualTo("[1]");
        assertThat(customer.getPayDate()).isEqualTo(LocalDate.of(2026, 1, 15));
        assertThat(customer.getRepurchaseCount()).isEqualTo(3);

        EcShop disabled = shop(12L, "停用店铺", "taobao", "1");
        when(shopService.listAll()).thenReturn(Arrays.asList(shop(11L, "测试店铺", "taobao", "0"), disabled));
        MockMultipartFile bad = workbook(new String[][]{
                {"店铺"}, {"停用店铺"}, {"不存在的店铺"},
        });

        EcExcelService.ImportResult failed = service.importCustomers(bad);

        assertThat(failed.getSuccess()).isZero();
        assertThat(failed.getErrors()).hasSize(2);
        assertThat(failed.getErrors().get(0)).contains("已停用");
        assertThat(failed.getErrors().get(1)).contains("不存在");
    }

    @Test
    @DisplayName("客户导入：同名店铺按平台列区分，未填平台且有多条时报错")
    void matchesShopByPlatform() {
        when(productService.mapByCode()).thenReturn(map("CP-001", product(1L, "CP-001")));
        when(shopService.listAll()).thenReturn(Arrays.asList(
                shop(11L, "同名店铺", "taobao", "0"), shop(12L, "同名店铺", "tmall", "0")));
        MockMultipartFile ok = workbook(new String[][]{
                {"店铺", "平台", "旺旺号", "关联产品"},
                {"同名店铺", "天猫", "ww02", "CP-001"},
                {"同名店铺", "taobao", "ww03", "CP-001"},
        });

        EcExcelService.ImportResult result = service.importCustomers(ok);

        assertThat(result.getSuccess()).isEqualTo(2);
        ArgumentCaptor<List<EcCustomer>> captor = listCaptor();
        verify(customerService).insertBatch(captor.capture());
        assertThat(captor.getValue().get(0).getShopId()).isEqualTo(12L);
        assertThat(captor.getValue().get(1).getShopId()).isEqualTo(11L);

        MockMultipartFile ambiguous = workbook(new String[][]{
                {"店铺", "旺旺号", "关联产品"},
                {"同名店铺", "ww04", "CP-001"},
        });
        EcExcelService.ImportResult failed = service.importCustomers(ambiguous);
        assertThat(failed.getSuccess()).isZero();
        assertThat(failed.getErrors()).hasSize(1);
        assertThat(failed.getErrors().get(0)).contains("多个平台");
    }

    /* ==================== 工单 ==================== */

    @Test
    @DisplayName("工单导入：状态、优先级按文字匹配，责任人可用用户名或昵称，截止日期留空交给工单规则")
    void importsWorkOrders() {
        when(productService.mapByCode()).thenReturn(map("CP-001", product(1L, "CP-001")));
        MockMultipartFile file = workbook(new String[][]{
                {"店铺", "产品编码", "链接", "项目内容", "执行内容", "执行状态", "优先级", "截止日期", "责任人", "备注"},
                {"测试店铺", "CP-001", "", "图片优化", "换主图", "正在处理", "高", "", "admin", ""},
                {"测试店铺", "CP-001", "", "图片优化", "", "", "", "2026-12-31", "管理员", ""},
        });

        EcExcelService.ImportResult result = service.importWorkOrders(file);

        assertThat(result.getSuccess()).isEqualTo(2);
        ArgumentCaptor<WorkOrderRequest> captor = ArgumentCaptor.forClass(WorkOrderRequest.class);
        verify(orderService, times(2)).create(captor.capture());
        WorkOrderRequest first = captor.getAllValues().get(0);
        assertThat(first.getStatus()).isEqualTo("1");
        assertThat(first.getPriority()).isEqualTo("3");
        assertThat(first.getAssigneeId()).isEqualTo(1L);
        assertThat(first.getDueDate()).isNull();
        WorkOrderRequest second = captor.getAllValues().get(1);
        assertThat(second.getStatus()).isEqualTo("0");
        assertThat(second.getPriority()).isEqualTo("2");
        assertThat(second.getDueDate()).isEqualTo(LocalDate.of(2026, 12, 31));
    }

    @Test
    @DisplayName("工单导出：包含平台列，值显示为字典标签")
    void exportsWorkOrderPlatform() throws Exception {
        WorkOrderRequest row = new WorkOrderRequest();
        row.setShopName("测试店铺");
        row.setShopPlatform("taobao");
        row.setProductCode("CP-001");
        row.setTypeName("图片优化");
        row.setStatus("0");
        row.setPriority("2");
        when(orderService.listAll(org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.isNull()))
                .thenReturn(Arrays.asList(row));

        byte[] bytes = service.exportWorkOrders(null, null, null, null, null, null, null, null, null).getBody();

        Workbook wb = WorkbookFactory.create(new java.io.ByteArrayInputStream(bytes));
        Sheet sheet = wb.getSheetAt(0);
        assertThat(cell(sheet, 0, 0)).isEqualTo("店铺");
        assertThat(cell(sheet, 0, 1)).isEqualTo("平台");
        assertThat(cell(sheet, 1, 1)).isEqualTo("淘宝");
        wb.close();
    }

    @Test
    @DisplayName("工单导入：停用的产品、未知的状态文字、未知责任人都会报错")
    void rejectsBadWorkOrderRows() {
        EcProduct disabled = product(2L, "CP-002");
        disabled.setStatus("1");
        when(productService.mapByCode()).thenReturn(map("CP-002", disabled));
        MockMultipartFile file = workbook(new String[][]{
                {"店铺", "产品编码", "项目内容", "执行状态", "责任人"},
                {"测试店铺", "CP-002", "图片优化", "已完成", "张三"},
        });

        EcExcelService.ImportResult result = service.importWorkOrders(file);

        assertThat(result.getSuccess()).isZero();
        assertThat(result.getErrors()).hasSize(3);
        assertThat(result.getErrors().get(0)).contains("已停用");
        assertThat(result.getErrors().get(1)).contains("执行状态");
        assertThat(result.getErrors().get(2)).contains("责任人");
        verify(orderService, never()).create(any());
    }

    /* ==================== 工具 ==================== */

    private static <T> Map<String, T> map(String key, T value) {
        Map<String, T> map = new HashMap<>();
        map.put(key, value);
        return map;
    }

    private static EcShop shop(Long id, String name, String platform, String status) {
        EcShop shop = new EcShop();
        shop.setShopId(id);
        shop.setShopName(name);
        shop.setPlatform(platform);
        shop.setStatus(status);
        return shop;
    }

    private static EcOption option(String code, String label) {
        EcOption option = new EcOption();
        option.setCode(code);
        option.setLabel(label);
        return option;
    }

    private static EcProduct product(Long id, String code) {
        EcProduct product = new EcProduct();
        product.setProductId(id);
        product.setProductCode(code);
        product.setProductName("产品" + code);
        product.setStatus("0");
        return product;
    }

    private static String cell(Sheet sheet, int row, int col) {
        Row r = sheet.getRow(row);
        return r == null || r.getCell(col) == null ? "" : r.getCell(col).toString();
    }

    @SuppressWarnings("unchecked")
    private List<EcProduct> savedProducts() {
        ArgumentCaptor<List<EcProduct>> captor = ArgumentCaptor.forClass(List.class);
        verify(productService).insertBatch(captor.capture());
        return captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private ArgumentCaptor<List<EcCustomer>> listCaptor() {
        return ArgumentCaptor.forClass(List.class);
    }

    /** 第一行是表头，其余是数据。 */
    private static MockMultipartFile workbook(String[][] rows) {
        try {
            Workbook wb = new XSSFWorkbook();
            Sheet sheet = wb.createSheet("data");
            for (int r = 0; r < rows.length; r++) {
                Row row = sheet.createRow(r);
                for (int c = 0; c < rows[r].length; c++) {
                    row.createCell(c).setCellValue(rows[r][c]);
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            wb.close();
            return new MockMultipartFile("file", "test.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", out.toByteArray());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
