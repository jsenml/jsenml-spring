# Contributing to JSenML Spring

JSenML Spring is released under the [Apache License, Version 2.0][apache-2.0]. By contributing to this project, you
agree that your contributions will be licensed under the same terms.

## How to Contribute

### Opening Issues or Discussions

1. Open an [issue][issues] to report bugs. Please include a clear description and, if possible, a minimal reproducible
   example, preferably the request or message that causes the problem and the Spring Boot version in use.
2. Open an issue or start a [discussion][discussions] to ask questions or propose new features.
3. Do not report security vulnerabilities publicly, see [SECURITY.md](SECURITY.md).

### Submitting a Pull Request

Before starting work on a feature, ask whether it is planned. Early coordination helps to avoid unnecessary effort.

1. Rebase or update your fork/branch against the current `main` branch.
2. Squash or clean up your commits to reduce unnecessary noise.
3. If your PR addresses an existing issue, reference it in the description.
4. Sign off every commit, see [Developer Certificate of Origin](#developer-certificate-of-origin-dco).
5. Run the full `./gradlew` before pushing: it applies formatting (`spotlessApply`), compiles, tests and checks the
   changelog.

Rules to keep in mind, described in [Development](docs/Development.md):

- Name tests `givenThis_whenThat_thenWhat` and cover both positive and negative cases.
- Add an entry to the `[Unreleased]` section of [CHANGELOG.md](CHANGELOG.md) and update the affected pages in `docs/` in
  the same change as the behavior they describe.

Your contribution may be modified during review or merged into a different branch than the original PR. You will remain
the author of your Git commits. Additional changes may be requested before merging.

## Developer Certificate of Origin (DCO)

By submitting a Pull Request or commit, you certify that you have the right to contribute the code under the project's
license (Apache License, Version 2.0), as defined by the [Developer Certificate of Origin][dco].

The DCO sign-off confirms that:

1. You wrote the code or otherwise have permission to submit it.
2. You agree to license your contribution under the [Apache License, Version 2.0][apache-2.0].
3. Project maintainers can safely merge your work without further IP verification.

If a PR contains unsigned commits, you will be asked to amend them.

### How to Sign Off

Add the following line at the end of your commit message:

```txt
Signed-off-by: Your Name <your.email@example.com>
```

If your Git `user.name` and `user.email` are configured, you can add the sign-off automatically:

```bash
git commit -s -m "message"
```

To sign off commits you have already made on your branch:

```bash
git rebase --signoff main
```

If you prefer not to expose your personal email, you may use your GitHub username and the GitHub-provided noreply
address, for example:

```txt
Signed-off-by: username <12345678+username@users.noreply.github.com>
```

Repository maintainers and code owners are not required to sign off their commits. For external contributors, every
commit in a PR must include a DCO sign-off.

## Code of Conduct

Please remain respectful, constructive, and considerate of others.

[dco]: https://developercertificate.org/
[discussions]: https://github.com/jsenml/jsenml-spring/discussions
[issues]: https://github.com/jsenml/jsenml-spring/issues
[apache-2.0]: https://www.apache.org/licenses/LICENSE-2.0
