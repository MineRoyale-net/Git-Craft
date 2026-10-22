package org.yuemi.git;

import org.bukkit.plugin.java.JavaPlugin;
import org.eclipse.jgit.api.AddCommand;
import org.eclipse.jgit.api.CheckoutCommand;
import org.eclipse.jgit.api.CreateBranchCommand;
import org.eclipse.jgit.api.CreateBranchCommand.SetupUpstreamMode;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.ListBranchCommand;
import org.eclipse.jgit.api.ListBranchCommand.ListMode;
import org.eclipse.jgit.api.ResetCommand.ResetType;
import org.eclipse.jgit.api.Status;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.StoredConfig;
import org.eclipse.jgit.transport.PushResult;
import org.eclipse.jgit.transport.RefSpec;
import org.eclipse.jgit.transport.RemoteRefUpdate;
import org.eclipse.jgit.transport.URIish;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;

public class GitManager implements AutoCloseable {

    private final File repoDir;
    private Git git;

    public GitManager(File repoDir) {
        this.repoDir = repoDir;
    }

    private Git getOrOpenGit() throws Exception {
        if (git == null) {
            git = Git.open(repoDir);
        }
        return git;
    }

    public boolean isCloned() {
        return new File(repoDir, ".git").exists();
    }

    public void cloneRepo(String url) throws Exception {
        this.git = Git.cloneRepository()
                .setURI(url)
                .setDirectory(repoDir)
                .call();
    }

    public void addAll() throws Exception {
        getOrOpenGit().add().addFilepattern(".").call();
    }

    public void addFiles(List<String> files) throws Exception {
        AddCommand add = getOrOpenGit().add();
        for (String file : files) {
            add.addFilepattern(file);
        }
        add.call();
    }

    public void commit(String message, String authorName, String authorEmail) throws Exception {
        getOrOpenGit()
                .commit()
                .setMessage(message)
                .setAuthor(authorName, authorEmail)
                .setCommitter(authorName, authorEmail)
                .call();
    }

    public String push(String username, String token) throws Exception {
        Git git = getOrOpenGit();
        Repository repository = git.getRepository();
        String fullBranch = repository.getFullBranch();
        if (!fullBranch.startsWith(Constants.R_HEADS)) {
            throw new IllegalStateException("Cannot push from a detached HEAD. Check out a branch first.");
        }

        Iterable<PushResult> results = git.push()
                .setRemote(Constants.DEFAULT_REMOTE_NAME)
                .setRefSpecs(new RefSpec(fullBranch + ":" + fullBranch))
                .setCredentialsProvider(new UsernamePasswordCredentialsProvider(username, token))
                .call();

        for (PushResult result : results) {
            for (RemoteRefUpdate update : result.getRemoteUpdates()) {
                if (update.getStatus() == RemoteRefUpdate.Status.REJECTED_NONFASTFORWARD) {
                    throw new IllegalStateException("Push rejected (non-fast-forward). Pull the latest changes first.");
                }
                if (update.getStatus() == RemoteRefUpdate.Status.REJECTED_REMOTE_CHANGED
                        || update.getStatus() == RemoteRefUpdate.Status.REJECTED_OTHER_REASON) {
                    throw new IllegalStateException("Push rejected: " + update.getMessage());
                }
            }
        }

        String branch = Repository.shortenRefName(fullBranch);
        StoredConfig config = repository.getConfig();
        config.setString("branch", branch, "remote", Constants.DEFAULT_REMOTE_NAME);
        config.setString("branch", branch, "merge", fullBranch);
        config.save();
        return branch;
    }

    public String getCurrentBranch() throws Exception {
        Repository repository = getOrOpenGit().getRepository();
        String fullBranch = repository.getFullBranch();
        return fullBranch.startsWith(Constants.R_HEADS)
                ? Repository.shortenRefName(fullBranch)
                : "(detached HEAD)";
    }

    public List<Ref> listBranches(boolean includeRemote, boolean remoteOnly) throws Exception {
        ListBranchCommand command = getOrOpenGit().branchList();
        if (remoteOnly) {
            command.setListMode(ListMode.REMOTE);
        } else if (includeRemote) {
            command.setListMode(ListMode.ALL);
        }
        return command.call();
    }

    public void createBranch(String name, String startPoint) throws Exception {
        validateBranchName(name);
        CreateBranchCommand command = getOrOpenGit().branchCreate().setName(name);
        if (startPoint != null && !startPoint.isBlank()) {
            String resolved = resolveStartPoint(startPoint);
            command.setStartPoint(resolved);
            if (resolved.startsWith(Constants.R_REMOTES)) {
                command.setUpstreamMode(SetupUpstreamMode.TRACK);
            }
        }
        command.call();
    }

    public void deleteBranch(String name, boolean force) throws Exception {
        getOrOpenGit().branchDelete().setBranchNames(name).setForce(force).call();
    }

    public boolean checkout(String branch) throws Exception {
        Git git = getOrOpenGit();
        Repository repository = git.getRepository();
        String localName = branch.startsWith(Constants.DEFAULT_REMOTE_NAME + "/")
                ? branch.substring(Constants.DEFAULT_REMOTE_NAME.length() + 1)
                : branch;

        if (repository.findRef(Constants.R_HEADS + localName) != null) {
            git.checkout().setName(localName).call();
            return false;
        }

        Ref remote = repository.findRef(Constants.R_REMOTES + Constants.DEFAULT_REMOTE_NAME + "/" + localName);
        if (remote == null) {
            throw new IllegalArgumentException("Branch not found: " + branch);
        }

        git.checkout()
                .setCreateBranch(true)
                .setName(localName)
                .setStartPoint(remote.getName())
                .setUpstreamMode(SetupUpstreamMode.TRACK)
                .call();
        return true;
    }

    public void createAndCheckout(String name, String startPoint) throws Exception {
        validateBranchName(name);
        CheckoutCommand command = getOrOpenGit().checkout()
                .setCreateBranch(true)
                .setName(name);
        if (startPoint != null && !startPoint.isBlank()) {
            String resolved = resolveStartPoint(startPoint);
            command.setStartPoint(resolved);
            if (resolved.startsWith(Constants.R_REMOTES)) {
                command.setUpstreamMode(SetupUpstreamMode.TRACK);
            }
        }
        command.call();
    }

    private static void validateBranchName(String name) {
        if (!Repository.isValidRefName(Constants.R_HEADS + name)) {
            throw new IllegalArgumentException("Invalid branch name: " + name);
        }
    }

    private String resolveStartPoint(String startPoint) throws Exception {
        Repository repository = getOrOpenGit().getRepository();
        for (String candidate : new String[]{
                startPoint,
                Constants.R_HEADS + startPoint,
                Constants.R_REMOTES + Constants.DEFAULT_REMOTE_NAME + "/" + startPoint,
                Constants.R_TAGS + startPoint
        }) {
            Ref ref = repository.findRef(candidate);
            if (ref != null) {
                return ref.getName();
            }
        }
        return startPoint;
    }

    @Override
    public void close() {
        if (git != null) {
            git.close();
            git = null;
        }
    }

    public void reset(ResetType type) throws Exception {
        getOrOpenGit().reset().setMode(type).call();
    }

    public void resetFile(String filePath) throws Exception {
        getOrOpenGit().reset().addPath(filePath).call();
    }

    public void initRepo(JavaPlugin plugin) throws Exception {
        if (git == null) {
            git = Git.init().setDirectory(repoDir).call();
        }

        File gitignore = new File(repoDir, ".gitignore");
        if (!gitignore.exists()) {
            try (InputStream in = plugin.getResource("gitignore.txt")) {
                if (in != null) {
                    Files.copy(in, gitignore.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    public void addRemote(String url) throws Exception {
        Git git = getOrOpenGit();
        git.remoteAdd()
                .setName(Constants.DEFAULT_REMOTE_NAME)
                .setUri(new URIish(url))
                .call();
        StoredConfig config = git.getRepository().getConfig();
        config.setString("remote", Constants.DEFAULT_REMOTE_NAME, "fetch",
                "+refs/heads/*:refs/remotes/" + Constants.DEFAULT_REMOTE_NAME + "/*");
        config.save();
    }

    public void setRemoteUrl(String url) throws Exception {
        getOrOpenGit().remoteSetUrl()
                .setRemoteName("origin")
                .setRemoteUri(new URIish(url))
                .call();
    }

    public void removeRemote() throws Exception {
        getOrOpenGit().remoteRemove()
                .setRemoteName("origin")
                .call();
    }

    public void fetch(String username, String token) throws Exception {
        getOrOpenGit()
                .fetch()
                .setRemote(Constants.DEFAULT_REMOTE_NAME)
                .setRefSpecs(new RefSpec("+refs/heads/*:refs/remotes/" + Constants.DEFAULT_REMOTE_NAME + "/*"))
                .setCredentialsProvider(new UsernamePasswordCredentialsProvider(username, token))
                .call();
    }

    public void pull(String username, String token) throws Exception {
        getOrOpenGit()
                .pull()
                .setCredentialsProvider(new UsernamePasswordCredentialsProvider(username, token))
                .call();
    }

    public Status getStatus() throws Exception {
        return getOrOpenGit().status().call();
    }
}
