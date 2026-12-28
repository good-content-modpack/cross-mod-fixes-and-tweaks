import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Standalone tool unit; pass a disposable directory, not authored assets. */
public final class BurntifyPngTest {
    public static void main(String[] args) throws Exception {
        var output = new BufferedImage(3, 1, BufferedImage.TYPE_INT_ARGB);
        var crest = new BufferedImage(3, 1, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 3; x++) output.setRGB(x, 0, 0x7f646464);
        crest.setRGB(0, 0, 0x00000000);
        crest.setRGB(1, 0, 0x80000000);
        crest.setRGB(2, 0, 0xff000000);
        BurntifyPng.applyCrestOverlay(output, crest);
        check(output.getRGB(0, 0) == 0x7f646464, "transparent crest must leave authored color and alpha");
        check(output.getRGB(1, 0) == 0x7f363636, "partial opacity must scale the crest weight");
        check(output.getRGB(2, 0) == 0x7f080808, "opaque crest keeps historical blend");
        var directory = Path.of(args[0]);
        var src = directory.resolve("input.png");
        var bad = directory.resolve("not-a-png");
        var dest = directory.resolve("disposable-output.png");
        ImageIO.write(output, "png", src.toFile());
        Files.writeString(bad, "not an image");
        try {
            BurntifyPng.main(new String[]{src.toString(), dest.toString(), bad.toString()});
            throw new AssertionError("Explicit undecodable overlay accepted");
        } catch (IllegalArgumentException expected) {
            check(expected.getMessage().contains("crest overlay"), "unexpected rejection: " + expected);
        }
        check(!Files.exists(dest), "conversion wrote a resource despite invalid crest input");
        BurntifyPng.main(new String[]{src.toString(), dest.toString()});
        check(ImageIO.read(dest.toFile()) != null, "two-argument conversion must remain supported");
        System.out.println("BurntifyPng: synthetic alpha and decode checks passed");
    }

    private static void check(boolean test, String message) {
        if (!test) throw new AssertionError(message);
    }
}
