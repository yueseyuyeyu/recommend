import http from './http'

/* ===== 认证 ===== */
/** 获取图形验证码：返回 { captchaId, image, expireSeconds } */
export const getCaptcha = () => http.get('/auth/captcha')
export const login = (data) => http.post('/auth/login', data)
export const register = (data) => http.post('/auth/register', data)
/** 服务端注销：把当前令牌加入黑名单，使其立即失效 */
export const logout = () => http.post('/auth/logout')
/** 修改密码（成功后当前令牌作废，需重新登录） */
export const changePassword = (data) => http.put('/user/password', data)

/* ===== 个人中心 ===== */
export const getUserProfile = () => http.get('/user/profile')
export const updateUserProfile = (data) => http.put('/user/profile', data)
export const getUserStats = () => http.get('/user/stats')
/** type: VIEW（浏览过，含点击）或 PURCHASE（买过） */
export const getUserHistory = (type = 'VIEW', pageNum = 1, pageSize = 12) =>
  http.get('/user/history', { params: { type, pageNum, pageSize } })

/** 上传头像，返回可访问的图片地址（不会自动写入资料，需再调用保存） */
export const uploadAvatar = (file) => {
  const formData = new FormData()
  formData.append('file', file)
  return http.post('/user/avatar', formData)
}

/* ===== 收货地址簿 ===== */
export const getAddresses = () => http.get('/user/addresses')
export const createAddress = (data) => http.post('/user/addresses', data)
export const updateAddress = (id, data) => http.put(`/user/addresses/${id}`, data)
export const deleteAddress = (id) => http.delete(`/user/addresses/${id}`)
export const setDefaultAddress = (id) => http.put(`/user/addresses/${id}/default`)

/* ===== 商品与类目 ===== */
export const getProducts = (params) => http.get('/products', { params })
export const getProduct = (id) => http.get(`/products/${id}`)
export const getCategories = () => http.get('/categories')

/* ===== 推荐 ===== */
export const getHomeRecommend = (topN = 10) =>
  http.get('/recommend/home', { params: { topN } })
export const getHotRecommend = (topN = 10) =>
  http.get('/recommend/hot', { params: { topN } })
export const getSimilarRecommend = (productId, topN = 10) =>
  http.get(`/recommend/similar/${productId}`, { params: { topN } })
export const getHybridRecommend = (itemId, topN = 10) =>
  http.get('/recommend/hybrid', { params: { itemId, topN } })
export const evaluateRecommend = (topN = 10) =>
  // 离线评测要扫全量行为并为每个用户算邻居，数据扩到几十万条后耗时可达数十秒，
  // 不能用全局 10s 超时，否则后台「重新评测」必然报超时。
  http.get('/recommend/evaluate', { params: { topN }, timeout: 180000 })

/**
 * 首页推荐流，游标分页，供无限滚动使用。
 *
 * 首次调用 cursor 传 null；之后把上一页返回的 nextCursor 原样回传。
 * 服务端只算一次排行池并缓存，翻页仅做切片，耗时与翻多深无关。
 */
export const getRecommendFeed = (cursor = null, pageSize = 10) =>
  http.get('/recommend/feed', { params: { cursor: cursor || undefined, pageSize } })

/**
 * 上报一次推荐曝光。
 *
 * 调用方不需要 await：曝光统计是观测手段，失败不应影响列表展示。
 */
export const reportExposure = (scene, productIds) =>
  http.post('/recommend/exposure', { scene, productIds })

/** 管理员：批量上下架商品，返回实际影响条数 */
export const updateProductStatusBatch = (ids, status) =>
  http.put('/admin/products/batch-status', { ids, status })

/**
 * 管理员：导出订单 CSV。
 *
 * responseType=blob 让响应保持二进制；拦截器识别不到业务响应体，
 * 会把原始 Blob 原样返回。
 */
export const exportOrdersCsv = (status) =>
  http.get('/admin/orders/export', { params: { status }, responseType: 'blob' })

/** 推荐点击率（后台）：曝光数与曝光后被点击的比例 */
export const getRecommendCtr = (days = 7) =>
  http.get('/admin/recommend/ctr', { params: { days } })

/* ===== 轮播图 ===== */
export const getCarousels = () => http.get('/carousels')

/* ===== 收藏 ===== */
export const addFavorite = (productId) => http.post(`/favorites/${productId}`)
export const removeFavorite = (productId) => http.delete(`/favorites/${productId}`)
export const getFavorites = (params) => http.get('/favorites', { params })
/** 一次性拿到当前用户收藏的全部商品 ID，用于列表页渲染红心 */
export const getFavoriteIds = () => http.get('/favorites/ids')
export const getFavoriteCount = () => http.get('/favorites/count')
export const checkFavorite = (productId) => http.get(`/favorites/check/${productId}`)

/* ===== 评价 ===== */
export const getReviews = (params) => http.get('/reviews', { params })
export const submitReview = (data) => http.post('/reviews', data)

/* ===== 行为上报 ===== */
export const reportBehavior = (data) => http.post('/behavior/report', data)

/* ===== 购物车 ===== */
export const getCart = () => http.get('/cart')
export const addCart = (data) => http.post('/cart', data)
export const updateCart = (cartId, data) => http.put(`/cart/${cartId}`, data)
export const removeCart = (cartId) => http.delete(`/cart/${cartId}`)
export const clearCart = () => http.delete('/cart')
export const getCartTotal = () => http.get('/cart/total')

/* ===== 订单 ===== */
export const createOrder = (data) => http.post('/orders', data)
export const getOrders = (params) => http.get('/orders', { params })
export const getOrderDetail = (orderNo) => http.get(`/orders/${orderNo}`)
export const cancelOrder = (orderNo) => http.post(`/orders/${orderNo}/cancel`)
/** 支付订单，payType: 1-支付宝 2-微信支付 3-银行卡 */
export const payOrder = (orderNo, payType) =>
  http.post(`/orders/${orderNo}/pay`, null, { params: { payType } })
/** 确认收货：已发货 → 已完成 */
export const confirmReceipt = (orderNo) => http.post(`/orders/${orderNo}/receipt`)
/** 订单状态变更历史 */
export const getOrderLogs = (orderNo) => http.get(`/orders/${orderNo}/logs`)

/* ===== 站内通知 ===== */
export const getNotifications = (pageNum = 1, pageSize = 10) =>
  http.get('/notifications', { params: { pageNum, pageSize } })
export const getUnreadCount = () => http.get('/notifications/unread-count')
export const markNotificationRead = (id) => http.put(`/notifications/${id}/read`)
export const markAllNotificationsRead = () => http.put('/notifications/read-all')

/* ===== 后台 ===== */
export const getStatistics = () => http.get('/admin/statistics')
export const getAdminProducts = (params) => http.get('/admin/products', { params })
export const createProduct = (data) => http.post('/admin/products', data)
export const updateProduct = (id, data) => http.put(`/admin/products/${id}`, data)
export const deleteProduct = (id) => http.delete(`/admin/products/${id}`)
export const updateProductStatus = (id, status) =>
  http.put(`/admin/products/${id}/status`, null, { params: { status } })
export const saveCategory = (data) => http.post('/admin/categories', data)
export const deleteCategory = (id) => http.delete(`/admin/categories/${id}`)
export const getAdminUsers = (params) => http.get('/admin/users', { params })
export const updateUserStatus = (id, status) =>
  http.put(`/admin/users/${id}/status`, null, { params: { status } })
export const getAdminOrders = (params) => http.get('/admin/orders', { params })
export const updateOrderStatus = (orderNo, status) =>
  http.put(`/admin/orders/${orderNo}/status`, null, { params: { status } })
/** 发货：选择配送方，trackingNo 留空时后端按规则自动生成 */
export const shipOrder = (orderNo, carrier, trackingNo) =>
  http.post(`/admin/orders/${orderNo}/ship`, null, { params: { carrier, trackingNo: trackingNo || undefined } })
/** 管理员确认收货，需发货满 7 天 */
export const adminConfirmReceipt = (orderNo) =>
  http.post(`/admin/orders/${orderNo}/confirm-receipt`)

/* ===== 后台：轮播图管理 ===== */
export const getAdminCarousels = () => http.get('/admin/carousels')
export const createCarousel = (data) => http.post('/admin/carousels', data)
export const updateCarousel = (id, data) => http.put(`/admin/carousels/${id}`, data)
export const deleteCarousel = (id) => http.delete(`/admin/carousels/${id}`)
export const updateCarouselStatus = (id, status) =>
  http.put(`/admin/carousels/${id}/status`, null, { params: { status } })
