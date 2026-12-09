// Draws the icon of the installer's "Sicherheit öffnen" link like the Datenschutz & Sicherheit entry in System
// Settings: the system symbol "hand.raised.fill" in white on a blue rounded square. Rendered on the build Mac,
// so the picture always matches its macOS.
//
// Usage: osascript -l JavaScript security-icon.js OUT.png
function run(argv) {
    ObjC.import("AppKit");
    const size = 512;
    const image = $.NSImage.alloc.initWithSize($.NSMakeSize(size, size));
    image.lockFocus;

    const tile = $.NSMakeRect(50, 50, 412, 412);
    const shape = $.NSBezierPath.bezierPathWithRoundedRectXRadiusYRadius(tile, 92, 92);
    const blue = (r, g, b) => $.NSColor.colorWithSRGBRedGreenBlueAlpha(r / 255, g / 255, b / 255, 1);
    $.NSGradient.alloc.initWithStartingColorEndingColor(blue(10, 108, 245), blue(48, 146, 255)).drawInBezierPathAngle(shape, 90);

    const config = $.NSImageSymbolConfiguration.configurationWithPointSizeWeight(262, $.NSFontWeightMedium);
    const symbol = $.NSImage.imageWithSystemSymbolNameAccessibilityDescription("hand.raised.fill", "Datenschutz & Sicherheit")
        .imageWithSymbolConfiguration(config);
    if (!symbol || symbol.isNil()) throw new Error("hand.raised.fill is not available");
    const s = symbol.size;
    const white = $.NSImage.alloc.initWithSize(s);
    white.lockFocus;
    symbol.drawInRectFromRectOperationFraction($.NSMakeRect(0, 0, s.width, s.height), $.NSZeroRect, $.NSCompositingOperationSourceOver, 1);
    $.NSColor.whiteColor.set;
    $.NSRectFillUsingOperation($.NSMakeRect(0, 0, s.width, s.height), $.NSCompositingOperationSourceAtop);
    white.unlockFocus;
    white.drawInRectFromRectOperationFraction(
        $.NSMakeRect((size - s.width) / 2, (size - s.height) / 2, s.width, s.height),
        $.NSZeroRect, $.NSCompositingOperationSourceOver, 1);

    image.unlockFocus;
    const png = $.NSBitmapImageRep.imageRepWithData(image.TIFFRepresentation)
        .representationUsingTypeProperties($.NSBitmapImageFileTypePNG, $({}));
    if (!png.writeToFileAtomically(argv[0], true)) throw new Error("could not write " + argv[0]);
}
