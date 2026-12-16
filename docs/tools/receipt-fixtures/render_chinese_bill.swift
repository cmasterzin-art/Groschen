import AppKit
// Renders app/src/androidTest/assets/receipts/synthetic_chinese_bill.png, a synthetic WeChat-style bill
// details screen for ChineseScreenshotScanTest (#1861). No real data. macOS only (AppKit, PingFang SC):
//   swift docs/tools/receipt-fixtures/render_chinese_bill.swift app/src/androidTest/assets/receipts/synthetic_chinese_bill.png
let width = 1080, height = 1920
let rep = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: width, pixelsHigh: height, bitsPerSample: 8,
    samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
NSGraphicsContext.saveGraphicsState()
NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: rep)
NSColor.white.setFill(); NSRect(x: 0, y: 0, width: width, height: height).fill()
func draw(_ text: String, x: Int, y: Int, size: CGFloat, bold: Bool = false, gray: Bool = false) {
    let font = NSFont(name: bold ? "PingFangSC-Semibold" : "PingFangSC-Regular", size: size)!
    let attrs: [NSAttributedString.Key: Any] = [.font: font, .foregroundColor: gray ? NSColor.gray : NSColor.black]
    NSAttributedString(string: text, attributes: attrs).draw(at: NSPoint(x: x, y: height - y))
}
draw("17:05", x: 60, y: 90, size: 40)
draw("账单详情", x: 420, y: 220, size: 52, bold: true)
draw("示例便利店", x: 400, y: 420, size: 48)
draw("-25.80", x: 360, y: 560, size: 110, bold: true)
let rows = [("当前状态", "支付成功"), ("支付时间", "2026年11月26日 17:05:12"), ("商品", "示例商品"),
            ("商户全称", "示例便利店有限公司"), ("付款方", "示例甲"), ("支付方式", "示例银行储蓄卡(1234)"),
            ("交易单号", "4200001234567890123456789012")]
for (i, row) in rows.enumerated() {
    let y = 760 + i * 110
    draw(row.0, x: 60, y: y, size: 42, gray: true)
    draw(row.1, x: 330, y: y, size: 42)
}
NSGraphicsContext.restoreGraphicsState()
try! rep.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: CommandLine.arguments[1]))
