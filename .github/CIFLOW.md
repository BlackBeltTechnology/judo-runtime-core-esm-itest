# Development Version and Branch Handling

This document describes the branching strategy, versioning policy, and CI/CD workflows used by this JUDO NG module. The approach is based on [GitFlow](https://www.atlassian.com/git/tutorials/comparing-workflows/gitflow-workflow).

## Branches

The repository uses the following branch types, each serving a specific role in the development lifecycle:

| Branch Pattern | Purpose | Based On |
|----------------|---------|----------|
| `develop` | Main development branch — latest sources of the active version | — |
| `feature/JNG-NNN_summary` | New features for the active version | `develop` |
| `release/X.Y.Z` or `X_Y_Z` | Stabilization before a release | `develop` |
| `bugfix/JNG-NNN_summary` | Fixes applied to release branches during testing | release branch |
| `support/JNG-NNN_summary` | Minor changes to a previous release | release branch |
| `hotfix/JNG-NNN_summary` | Urgent fixes applied to both release and master | `master` |
| `master` | Latest released sources of the active version | — |

```mermaid
gitGraph
    commit id: "initial"
    branch develop
    commit id: "dev-1"
    branch feature/JNG-1
    commit id: "feat-1"
    commit id: "feat-2"
    checkout develop
    merge feature/JNG-1 id: "merge-feat-1"
    branch feature/JNG-3
    commit id: "feat-3"
    checkout develop
    merge feature/JNG-3 id: "merge-feat-3"
    branch release/1.0-beta1
    commit id: "rc-1"
    branch bugfix/JNG-4
    commit id: "fix-1"
    checkout release/1.0-beta1
    merge bugfix/JNG-4 id: "merge-fix"
    checkout develop
    merge release/1.0-beta1 id: "merge-release"
    checkout master
    merge release/1.0-beta1 id: "release-1.0"
```

## Version Numbers

Versions follow semantic versioning with these rules:

| Situation | Version Change |
|-----------|---------------|
| Starting a **feature/** branch | No change |
| Starting a **release/** branch | 2nd number on `develop` incremented |
| Starting a **bugfix/** branch | No change (applied during pre-release testing) |
| Starting a **support/** branch | 3rd number incremented |
| Starting a **hotfix/** branch | 4th number incremented |

On `develop` and `increment/*` branches, the deployed version includes a timestamp and commit hash:
`major.minor.qualifier.YYYYMMddHHmmss_commitId_branchName`

On `master` and `release/*` branches, the clean version from `pom.xml` (without `-SNAPSHOT`) is used.

## GitHub Actions Workflows

The CI/CD pipeline consists of four interconnected workflows:

```mermaid
flowchart TD
    subgraph "build.yml"
        B1[Push on develop<br/>or PR on develop/master/release/*]
        B1 --> B2{Branch type?}
        B2 -->|master, release/*| B3[Version from pom.xml<br/>without -SNAPSHOT]
        B2 -->|develop, increment/*| B4[Version with timestamp<br/>+ commit + branch]
        B3 --> B5[Build & Deploy to Nexus]
        B4 --> B5
        B5 --> B6[Create git tag<br/>v-version]
        B6 --> B7{increment/* or release/*?}
        B7 -->|Yes| B8[Create merge-pr/ tag]
        B8 -.-> MPT[Trigger merge-pr-tagged.yml]
        B6 --> B9{develop?}
        B9 -->|Yes| B10[Build changelog<br/>+ GitHub prerelease]
    end
```

```mermaid
flowchart TD
    subgraph "merge-pr-tagged.yml"
        M1[Push on merge-pr/* tag]
        M1 --> M2[Extract version from tag]
        M2 --> M3{Version format?}
        M3 -->|major.minor.qualifier| M4[Merge PR to master]
        M4 -.-> CROM[Trigger create-release-on-master.yml]
        M3 -->|other| M5[Squash PR to develop]
        M5 -.-> BUILD[Trigger build.yml]
        M4 --> M6[Delete merge-pr/ tag]
        M5 --> M6
    end
```

```mermaid
flowchart TD
    subgraph "create-release-on-master.yml"
        C1[Push on master]
        C1 --> C2[Get version from tag]
        C2 --> C3[Build changelog]
        C3 --> C4[Create GitHub release<br/>latest]
    end
```

```mermaid
flowchart TD
    subgraph "release.yml"
        R1[Manual trigger<br/>with version or 'auto']
        R1 --> R2{Version?}
        R2 -->|auto| R3[Use pom.xml version<br/>without -SNAPSHOT]
        R2 -->|specified| R4[Use given version]
        R3 --> R5[Calculate next version<br/>qualifier + 1]
        R4 --> R5
        R5 --> R6[Create PR on master<br/>with release version]
        R6 -.-> BUILD1[Trigger build.yml]
        R5 --> R7[Create PR on develop<br/>with next version]
        R7 -.-> BUILD2[Trigger build.yml]
    end
```

### Workflow Interaction Summary

```mermaid
flowchart LR
    PUSH[Push/PR] --> BUILD[build.yml]
    BUILD -->|tag| MERGE[merge-pr-tagged.yml]
    MERGE -->|to master| RELEASE_MASTER[create-release-on-master.yml]
    MERGE -->|to develop| BUILD
    MANUAL[Manual Trigger] --> RELEASE[release.yml]
    RELEASE --> BUILD
```

## Development Rules

> **Important:** There is no commit without a ticket number. Every pull request and commit must reference a JIRA ticket (`JNG-xxx`).

Issue tracking: [JIRA Dashboard](https://blackbelt.atlassian.net/jira/dashboards)
