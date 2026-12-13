export const pending = item => [1, 2].includes(item?.refundStatus)

// 旧列表中的申请可能已被其他客服裁定，买家也可能已更正退货运单。
export async function fetchReview(item, getOrder, listRefunds) {
  const [{ data: order }, refund] = await Promise.all([
    getOrder(item.refundNo),
    pending(item)
      ? listRefunds({ orderNo: item.orderNo }).then(({ rows }) => rows.find(row => row.refundNo === item.refundNo))
      : item
  ])
  if (!refund || !order || order.orderNo !== refund.orderNo) throw new Error('订单与售后记录不匹配')
  return { order, refund }
}
