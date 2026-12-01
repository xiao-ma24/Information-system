package com.ustb.logistics.module.charge;

/**
 * 收费单缴清事件。
 *
 * 收费模块只负责「记账」，不关心这笔钱对应的是停车、住宿还是水电；
 * 需要联动放行/激活的业务（如校内停车）自行监听本事件。
 * 这样 charge 模块不需要反向依赖 parking 模块。
 *
 * @param chargeId   收费单编号
 * @param sourceType 来源类型（METER / PARKING / PARK_ANNUAL / PARK_ENTRY / null）
 * @param sourceId   来源单据编号
 */
public record ChargePaidEvent(Long chargeId, String sourceType, Long sourceId) {
}
