# Security

## Reporting a hole

Please do not open a public issue. Use "Report a vulnerability" on this repository's
[Security page](https://github.com/egdels/holdapose/security); only the maintainer sees it. Say which
version, which system and how to repeat it. **Never send your own history of trainings.**

This is a project of one person in their free time. You get an answer as soon as possible, as a rule
within two weeks. Only the newest version gets fixes. The app never uses the network and cannot
announce them: choose Watch, Custom, Releases on GitHub.

## Signing (for the maintainer)

The app is signed with the same key as the maintainer's other apps; its certificate is in
`app/certificate.sha256`. On GitHub the key is only in the environment `release`, which asks before every
use and accepts only `main` and tags `v*`. A second copy is kept offline, in another place. The check that a
tag is on `main` is part of the workflow, and so of the tagged commit: it does not hold against somebody who
may push tags. Two rulesets on GitHub therefore keep tags `v*` to the maintainer: "tag creation" lets only
an administrator create one, "tag" lets nobody change or delete one. Look at the tag before approving.

**A release.** Raise `appVersion` in `gradle.properties`, push to `main`, wait for the build, then push a
tag such as `v1.2.3`, or `v1.2.3-rc1` for a pre-release, and approve the job "sign". Never put another
file under the same version: a pre-release has its tag in the name of its file and of its version
(`1.2.3-rc1`), a run started by hand `1.2.3-trial.<commit>`. What such a run signs is no release; do not
pass it on. It is deleted after three days. The version code comes from `appVersion`: to release after a pre-release that
people have installed, that is enough, as Android also accepts the same number again.

**The key is lost.** There can be no more updates: a new key needs a new installation, which deletes the
trainings on the phone unless they are in a shared folder. Say so in the release and here.

**The key is stolen.** This concerns all the apps signed with it. Delete the secrets on GitHub, change the password and tokens, look through the last
runs, tags and releases, and publish an advisory that names the last trustworthy version and its checksum.
Updates for those who have the app need a rotation from the old to a new key (`apksigner rotate`). The
workflow cannot do that yet: `apksigner sign` then needs both keys and `--lineage`, and its check expects one
certificate where there will be two. Change `release.yml` and `app/certificate.sha256` together, and try it
with a run by hand, before the first tag. Signed with the new key alone, the app would be refused as an
update. The rotation does not take the old key from the thief: say in the advisory which certificate counts.
