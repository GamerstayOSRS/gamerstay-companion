package net.runelite.pluginhub.packager;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import net.runelite.pluginhub.uploader.Util;

/** Exercise the official packager on committed local source. No remote fetch or upload. */
public final class LocalBuild
{
    public static void main(String[] args) throws Exception
    {
        File marker = new File("plugin-hub/plugins/gamerstay-companion").getCanonicalFile();
        File out = new File(args[1]);
        Files.createDirectories(out.toPath());
        try (Plugin plugin = new Plugin(marker))
        {
            // Use the packager's test checkout location instead of downloading from GitHub.
            Process checkout = new ProcessBuilder("git", "clone", "-q", "--no-hardlinks", "--",
                args[0], plugin.repositoryDirectory.getAbsolutePath()).inheritIO().start();
            if (checkout.waitFor() != 0) throw new IllegalStateException("Local checkout failed");
            Process select = new ProcessBuilder("git", "checkout", "-q", "--detach", args[2])
                .directory(plugin.repositoryDirectory).inheritIO().start();
            if (select.waitFor() != 0) throw new IllegalStateException("Cannot select candidate commit");
            try
            {
                plugin.build(Util.readRLVersion(), true);
                plugin.copyArtifacts(out);
                Files.copy(plugin.getApiFile().toPath(), out.toPath().resolve("gamerstay-companion.api"));
                System.out.println("Packaged " + plugin.getDisplayData().getDisplayName());
            }
            catch (Exception ex)
            {
                Files.copy(plugin.getLogFile().toPath(), out.toPath().resolve("failure.log"),
                    StandardCopyOption.REPLACE_EXISTING);
                throw ex;
            }
        }
    }
}
