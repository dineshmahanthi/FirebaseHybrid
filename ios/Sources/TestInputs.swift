import UIKit

/// Inputs are generated in code, so every run uses the same data and no assets are needed.
/// They match the Android app's inputs.
enum TestInputs {
  static let shortText = "In two sentences, explain why running AI on a phone helps privacy."

  static let messageWithTasks =
    "Hi! Please send the invoice to Priya by Friday, book the hall for the 12th, "
    + "and remember to call the electrician."

  private static let receiptLines = [
    "GREEN LEAF MARKET",
    "Rice 5 kg        420.00",
    "Milk 2 L         128.00",
    "Tomatoes 1 kg     40.00",
    "TOTAL            588.00",
  ]

  private static let reportLines = [
    "SITE VISIT REPORT",
    "Water pump 2 is leaking at the lower seal.",
    "Replacement seal ordered, expected in three days.",
    "Pump 1 is working normally.",
  ]

  static func longText(entries: Int) -> String {
    let log = (0..<entries)
      .map { "Entry \($0): the pump was checked and no fault was found today." }
      .joined(separator: " ")
    return "Summarise the following log in one sentence.\n" + log
  }

  static func receiptImage() throws -> CGImage {
    let size = CGSize(width: 640, height: 400)
    let format = UIGraphicsImageRendererFormat()
    format.scale = 1
    format.opaque = true
    let image = UIGraphicsImageRenderer(size: size, format: format).image { context in
      UIColor.white.setFill()
      context.fill(CGRect(origin: .zero, size: size))
      draw(receiptLines, fontSize: 34, x: 30)
    }
    guard let cgImage = image.cgImage else {
      throw RouteError(description: "Couldn't create the receipt image.")
    }
    return cgImage
  }

  static func reportPDF() -> Data {
    let page = CGRect(x: 0, y: 0, width: 595, height: 842)
    return UIGraphicsPDFRenderer(bounds: page).pdfData { context in
      context.beginPage()
      draw(reportLines, fontSize: 16, x: 40)
    }
  }

  private static func draw(_ lines: [String], fontSize: CGFloat, x: CGFloat) {
    let attributes: [NSAttributedString.Key: Any] = [
      .font: UIFont.monospacedSystemFont(ofSize: fontSize, weight: .regular),
      .foregroundColor: UIColor.black,
    ]
    for (index, line) in lines.enumerated() {
      let origin = CGPoint(x: x, y: fontSize * 2 * CGFloat(index) + fontSize)
      (line as NSString).draw(at: origin, withAttributes: attributes)
    }
  }
}
