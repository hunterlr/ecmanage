package com.lingxiao.modules.ec.dto;

import com.lingxiao.modules.ec.entity.EcProductSales;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 销售信息的新增 / 修改 / 详情结构。
 *
 * <p>多值字段在这里是数组，落库时转成 JSON 文本存 {@link EcProductSales}。</p>
 */
@Data
public class SalesRequest {

    private Long productId;

    private List<PurchasePriceRow> purchasePrices;

    private BigDecimal salePrice;

    private List<CompetitorPriceRow> competitorPrices;

    private String sellingPoints;

    private String materialStatus;

    /** 文件 ID */
    private List<String> images;

    private String remark;

    /** 详情返回用 */
    private Long salesId;

    private String productCode;

    private String productName;

    private String spec;

    private Integer purchaseCount;

    private Integer competitorCount;
}
