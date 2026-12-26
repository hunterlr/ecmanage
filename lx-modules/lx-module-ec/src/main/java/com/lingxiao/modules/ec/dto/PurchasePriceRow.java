package com.lingxiao.modules.ec.dto;

import lombok.Data;

import java.math.BigDecimal;

/** 销售信息里的采购价格行：一个供应商一行。 */
@Data
public class PurchasePriceRow {

    private String supplier;

    private BigDecimal price;

    private String remark;
}
