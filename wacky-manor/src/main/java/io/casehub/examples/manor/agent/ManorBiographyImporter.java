package io.casehub.examples.manor.agent;

import io.casehub.neocortex.memory.seeding.biography.BiographyLoader;
import io.casehub.neocortex.memory.seeding.biography.BiographyProfile;
import org.jboss.logging.Logger;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.FileSystemAlreadyExistsException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** Imports each character's biography ({@code META-INF/eidos/biographies/<id>/}). */
public final class ManorBiographyImporter {

    private static final Logger log = Logger.getLogger(ManorBiographyImporter.class);

    /** Receives a loaded biography; production passes {@code BiographyImportRunner::run}. */
    @FunctionalInterface
    public interface Sink {
        void run(BiographyProfile profile, String agentId, String tenantId);
    }

    /** Biographies are keyed by the character's original id. */
    static final String BIOGRAPHY_ROOT = "META-INF/eidos/biographies/";

    private ManorBiographyImporter() {}

    /** A classpath directory as a path: a plain directory, or a directory inside a jar. */
    static Path classpathDirectory(String resource) {
        var url = Thread.currentThread().getContextClassLoader().getResource(resource);
        if (url == null) {
            url = ManorBiographyImporter.class.getClassLoader().getResource(resource);
        }
        if (url == null) {
            return null;
        }
        try {
            var uri = url.toURI();
            if ("jar".equals(uri.getScheme())) {
                try {
                    FileSystems.newFileSystem(uri, Map.of());
                } catch (FileSystemAlreadyExistsException alreadyOpen) {
                    // reuse the open file system
                }
            }
            return Path.of(uri);
        } catch (URISyntaxException | IOException e) {
            throw new IllegalStateException("Cannot read biography resource " + url, e);
        }
    }

    /**
     * Loads and imports the biography of each character in {@code worldIds}, under its world id.
     *
     * @return the biography directory used, per world id
     */
    public static Map<String, Path> importAll(Collection<String> worldIds, ProfileCharacterIds ids,
                                              BiographyLoader loader, Sink sink, String tenantId) {
        var imported = new LinkedHashMap<String, Path>();
        for (String worldId : worldIds) {
            String originalId = ids.originalId(worldId);
            var charBioDir = classpathDirectory(BIOGRAPHY_ROOT + originalId);
            if (charBioDir != null && Files.isDirectory(charBioDir)) {
                var bioProfile = loader.loadAll(charBioDir, worldId, tenantId);
                sink.run(bioProfile, worldId, tenantId);
                imported.put(worldId, charBioDir);
                log.infof("Biography import: %s (%s) — %d personality profiles, %d life events, %d goals",
                          worldId, originalId, bioProfile.personalityProfiles().size(),
                          bioProfile.lifeEvents().size(), bioProfile.goals().size());
            }
        }
        return imported;
    }
}
