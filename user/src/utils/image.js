import defaultProductImage from '@/assets/images/default-product.png'
import defaultAvatarImage from '@/assets/images/default-avatar.png'
import defaultShopImage from '@/assets/images/default-shop.png'
import blindBoxImage from '@/assets/images/BlindBox.png'

export const DEFAULT_PRODUCT_IMAGE = defaultProductImage
export const DEFAULT_AVATAR_IMAGE = defaultAvatarImage
export const DEFAULT_SHOP_IMAGE = defaultShopImage
export const BLIND_BOX_IMAGE = blindBoxImage

export function getProductImageUrl(imagePath, fallback = DEFAULT_PRODUCT_IMAGE) {
  if (Array.isArray(imagePath)) return getProductImageUrl(imagePath[0], fallback)
  if (imagePath && typeof imagePath === 'object') {
    return getProductImageUrl(imagePath.default || imagePath.url, fallback)
  }
  if (typeof imagePath !== 'string' || !imagePath.trim()) return fallback

  const path = imagePath.trim()
  if (path.endsWith('/blind_box_mystery.jpg')) return BLIND_BOX_IMAGE
  if (/^(https?:\/\/|\/\/|data:image\/|blob:)/i.test(path)) return path
  const absolutePath = path.startsWith('/') ? path : `/${path}`
  if (absolutePath.startsWith('/assets/') || absolutePath.startsWith('/src/assets/') || absolutePath.includes('/src/assets/images/')) {
    return absolutePath
  }

  const basePath = import.meta.env.VITE_APP_BASE_API || '/dev-api'
  if (absolutePath.startsWith(`${basePath}/`)) return absolutePath
  const resourcePath = absolutePath.replace(/^\/(dev-api|stage-api|prod-api)(?=\/)/, '')
  return basePath + resourcePath
}

export function handleImageError(event, fallback = DEFAULT_PRODUCT_IMAGE) {
  const image = event.currentTarget
  if (image.getAttribute('src') !== fallback) image.src = fallback
}

// 检查图片是否存在
export function checkImageExists(url) {
  return new Promise((resolve) => {
    const img = new Image();
    img.onload = () => resolve(true);
    img.onerror = () => resolve(false);
    img.src = url;
  });
}
