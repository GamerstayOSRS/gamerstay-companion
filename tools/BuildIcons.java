import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Run from the project root with java tools/BuildIcons.java. Not part of the plugin. */
class BuildIcons
{
    public static void main(String[] args) throws Exception
    {
        BufferedImage source = ImageIO.read(new File("tools/helmet-source.png"));
        if (source.getWidth() != source.getHeight()) throw new IllegalArgumentException("Expected square mascot");
        BufferedImage icon = source;
        // Downsample progressively for readable edges on the small sidebar icon.
        while (icon.getWidth() > 48)
        {
            int size = Math.max(48, icon.getWidth() / 2);
            BufferedImage next = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = next.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(icon, 0, 0, size, size, null);
            g.dispose();
            icon = next;
        }
        ImageIO.write(icon, "png", new File("icon.png"));
        ImageIO.write(icon, "png", new File("src/main/resources/com/ironassistant/gamerstay-icon.png"));
    }
}
