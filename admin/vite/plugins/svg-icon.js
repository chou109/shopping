import svgSpritePlugin from '@pivanov/vite-plugin-svg-sprite'
import path from 'path'

export default function createSvgIcon() {
    return svgSpritePlugin({
        iconDirs: [path.resolve(process.cwd(), 'src/assets/icons/svg')],
        symbolId: 'icon-[name]',
        svgDomId: '__svg__icons__dom__',
        // 旧图标只声明了宽高。生成 symbol 前补齐 viewBox，避免默认的 24 × 24 裁切路径。
        svgoConfig: {
            plugins: [
                'removeDimensions',
                { name: 'preset-default', params: { overrides: { cleanupIds: false, mergePaths: false } } }
            ]
        },
        verbose: false
    })
}
