package org.yuemi.git;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.MergeResult;
import org.eclipse.jgit.api.Status;
import org.eclipse.jgit.transport.RefSpec;
import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class GitManagerMergeTest {

    @Test
    public void pullLeavesConflictsResolvableAndPreventsAnotherPullUntilCommitted() throws Exception {
        Path root = Files.createTempDirectory("gitcraft-merge-test");
        Path barePath = root.resolve("origin.git");
        Path seedPath = root.resolve("seed");
        Path localPath = root.resolve("local");
        Path remotePath = root.resolve("remote-work");

        try (Git bare = Git.init().setBare(true).setDirectory(barePath.toFile()).call();
             Git seed = Git.init().setDirectory(seedPath.toFile()).call()) {
            seed.getRepository().getConfig().setString("user", null, "name", "Test User");
            seed.getRepository().getConfig().setString("user", null, "email", "test@example.invalid");
            seed.getRepository().getConfig().save();
            Files.writeString(seedPath.resolve("shared.txt"), "base\n");
            seed.add().addFilepattern("shared.txt").call();
            seed.commit().setMessage("base").setAuthor("Test User", "test@example.invalid")
                    .setCommitter("Test User", "test@example.invalid").call();
            seed.remoteAdd().setName("origin").setUri(new org.eclipse.jgit.transport.URIish(barePath.toUri().toString())).call();
            seed.push().setRemote("origin").setRefSpecs(new RefSpec("refs/heads/master:refs/heads/master")).call();
        }

        try (Git local = Git.cloneRepository().setURI(barePath.toUri().toString()).setDirectory(localPath.toFile()).call();
             Git remote = Git.cloneRepository().setURI(barePath.toUri().toString()).setDirectory(remotePath.toFile()).call()) {
            configureIdentity(local);
            configureIdentity(remote);

            Files.writeString(localPath.resolve("shared.txt"), "local change\n");
            local.add().addFilepattern("shared.txt").call();
            local.commit().setMessage("local change").call();

            Files.writeString(remotePath.resolve("shared.txt"), "remote change\n");
            remote.add().addFilepattern("shared.txt").call();
            remote.commit().setMessage("remote change").call();
            remote.push().setRemote("origin").call();

            try (GitManager manager = new GitManager(localPath.toFile())) {
                assertEquals(MergeResult.MergeStatus.CONFLICTING, manager.pull("", ""));
                assertEquals(List.of("shared.txt"), manager.getConflictingFiles());
                assertThrows(IllegalStateException.class, () -> manager.pull("", ""));
                assertThrows(IllegalStateException.class, () -> manager.push("", ""));

                Files.writeString(localPath.resolve("shared.txt"), "resolved change\n");
                manager.addFiles(List.of("shared.txt"));
                manager.commit("Resolve merge conflict", "Test User", "test@example.invalid");

                Status status = manager.getStatus();
                assertTrue(status.getConflicting().isEmpty());
                assertTrue(status.getModified().isEmpty());
                assertEquals("resolved change\n", Files.readString(localPath.resolve("shared.txt")));
                assertFalse(manager.getCurrentBranch().startsWith("("));
                assertEquals(MergeResult.MergeStatus.ALREADY_UP_TO_DATE, manager.pull("", ""));
            }
        }
    }

    private static void configureIdentity(Git git) throws Exception {
        git.getRepository().getConfig().setString("user", null, "name", "Test User");
        git.getRepository().getConfig().setString("user", null, "email", "test@example.invalid");
        git.getRepository().getConfig().save();
    }
}
