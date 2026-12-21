# 3. Releasing a new version

This guide is for whoever maintains the repository. It explains how to publish a version of ReelBox, so that a tested
jar appears on the [Releases page](https://github.com/labs-netdevspances/reelbox-movie/releases) for students to
download and deploy.

You don't upload anything yourself. You push a **tag** to GitHub, and a GitHub Actions workflow
(`.github/workflows/release.yml`) builds the jar, runs the tests and publishes the release.

```
  develop ──── pull request ────▶ main ──── tag v1.1.0 ────▶ GitHub Actions ────▶ Release v1.1.0
  (work happens here)        (what students get)          build + 31 tests        jar + checksum
```

---

## Branches and tags in this repository

| | What it is | Rule |
|---|---|---|
| `develop` | Where changes are made and tried | Push to it freely |
| `main` | The default branch: what students clone | Only changes through a pull request from `develop` |
| `v1.0.0`, `v1.1.0`, … | A **tag**: a permanent name for one commit | Only on `main`, and never moved once its release is published |

A branch moves forward with every commit. A tag stays on the commit where you put it. That's why releases are made
from tags: `v1.1.0` always means exactly the same code, and the jar on the release was built from it.

---

## Choosing the version number

ReelBox uses [semantic versioning](https://semver.org/): `MAJOR.MINOR.PATCH`.

| Change since the last release | Bump | Example |
|---|---|---|
| Bug fixes only | PATCH | `1.1.0` → `1.1.1` |
| New features that work with existing deployments as they are | MINOR | `1.1.1` → `1.2.0` |
| Something deployments must change to upgrade, such as a new required environment variable or a removed setting | MAJOR | `1.2.0` → `2.0.0` |

A new Flyway migration that Flyway applies on its own on startup (such as adding a column) is a MINOR change. A change
that needs manual work on existing databases is MAJOR; say what to do in the release notes.

---

## Step by step

The example releases `1.1.0`. Use your own version number throughout.

### 1. Set the version on `develop`

```bash
git switch develop
git pull
mvn -q versions:set -DnewVersion=1.1.0 -DgenerateBackupPoms=false
```

This changes `<version>` in `pom.xml`, which also renames the jar to `movie-rental-1.1.0.jar`. You can instead edit the
line by hand: it's the `<version>` right under `<artifactId>movie-rental</artifactId>`, not the one in `<parent>`.

Check that everything still passes, then commit and push:

```bash
mvn clean package                    # builds the jar and runs the tests, like the workflow will
git commit -am "chore: release 1.1.0"
git push
```

> **First release:** `pom.xml` already says `1.0.0`, so for `v1.0.0` skip this step.

### 2. Merge `develop` into `main`

Open a pull request from `develop` to `main`:

<https://github.com/labs-netdevspances/reelbox-movie/compare/main...develop>

Read the list of commits and changed files. That's exactly what students will get. Then merge it with **Create a merge
commit**.

> Avoid **Squash and merge** here. Squashing writes a new commit on `main` that `develop` doesn't have, so the next
> pull request shows old changes again and can report conflicts.

### 3. Tag `main` and push the tag

```bash
git switch main
git pull                             # get the merge you just made
git log --oneline -1                 # check this is the merge commit
git tag -a v1.1.0 -m "ReelBox 1.1.0"
git push origin v1.1.0
```

- The tag name is `v` followed by the version in `pom.xml`: `v1.1.0`, not `1.1.0` or `v1.1`.
- `-a` makes an *annotated* tag, which records who tagged and when. That's the usual choice for releases.
- `git push` alone doesn't send tags. Push each tag by name, as above.

### 4. Watch the workflow

Pushing the tag starts the **Release** workflow. Follow it under the repository's **Actions** tab, or in the terminal:

```bash
gh run watch                         # pick the "Release" run
```

It takes a few minutes and runs these steps:

1. Checks that the tag matches the version in `pom.xml`. Stops if not.
2. Builds the jar with Java 21 and runs the tests. Stops if any test fails.
3. Writes a SHA-256 checksum of the jar.
4. Creates the release with the jar, the checksum and the release notes.

### 5. Check the release

Open the [Releases page](https://github.com/labs-netdevspances/reelbox-movie/releases). The new release should have:

- `movie-rental-1.1.0.jar` and `movie-rental-1.1.0.jar.sha256`
- notes with run instructions, followed by **What's Changed**: the pull requests merged since the previous release,
  written by GitHub

To add upgrade instructions or highlights, choose **Edit** on the release and write them above the generated notes.

Then try the published jar itself:

```bash
gh release download v1.1.0 -R labs-netdevspances/reelbox-movie
sha256sum -c movie-rental-1.1.0.jar.sha256          # macOS: shasum -a 256 -c movie-rental-1.1.0.jar.sha256
java -jar movie-rental-1.1.0.jar                    # open http://localhost:8080
```

### 6. Tell students

Send them the release link, `https://github.com/labs-netdevspances/reelbox-movie/releases/tag/v1.1.0`. To upgrade
a deployment they replace the jar and restart the app (see "Deploy a new version" in
[the AWS guide](02-deploy-aws.md)). Flyway applies any new migrations on startup.

---

## When something goes wrong

### The workflow failed, and there is no release

Nothing was published, so you can reuse the version number. Open the failed run in **Actions** and read the step that
failed:

| Failed step | Cause | Fix |
|---|---|---|
| *Check that the tag matches the version in pom.xml* | Tag `v1.1.0`, but `pom.xml` says something else | Step 1 was missed or not merged. Fix `pom.xml` on `develop` and merge again. |
| *Build and run the tests* | A test fails on GitHub | Run `mvn clean package` locally, fix on `develop`, merge again. |
| *Publish the release* | A release with this tag already exists | Check it isn't in use, then delete it ([below](#deleting-a-release-only-if-no-one-has-used-it)) |

Then move the tag to the fixed commit on `main`: delete it, recreate it, and push it again.

```bash
git push origin --delete v1.1.0      # remove the tag from GitHub
git tag -d v1.1.0                    # remove it locally
git switch main && git pull
git tag -a v1.1.0 -m "ReelBox 1.1.0"
git push origin v1.1.0               # starts the workflow again
```

### The release is published, but it has a bug

**Don't delete it or move its tag.** Students may already have downloaded or deployed it. A tag that points to
different code from one day to the next makes "which version are you running?" impossible to answer.

Fix the bug on `develop` and release the next PATCH version (`1.1.1`) with the same steps. If the broken version
could do harm, edit its release, add a warning at the top of the notes ("Don't use: upgrade to 1.1.1"), and you can
tick **Set as a pre-release** so it's no longer shown as the latest.

### Deleting a release (only if no one has used it)

```bash
gh release delete v1.1.0 --cleanup-tag --yes -R labs-netdevspances/reelbox-movie
git tag -d v1.1.0
```

`--cleanup-tag` deletes the tag on GitHub too.

---

## Checklist

- [ ] `pom.xml` on `develop` has the new version, and `mvn clean package` passes
- [ ] Pull request `develop` → `main` reviewed and merged with a merge commit
- [ ] Annotated tag `v<version>` created on `main` and pushed
- [ ] The **Release** workflow passed
- [ ] The release has the jar and `.sha256` file, and the downloaded jar starts
- [ ] Students have the link
