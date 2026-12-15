package workflows

import io.typeflows.github.workflow.Conditions.always
import io.typeflows.github.workflow.GitHub
import io.typeflows.github.workflow.Job
import io.typeflows.github.workflow.Permission.Checks
import io.typeflows.github.workflow.Permission.Contents
import io.typeflows.github.workflow.PermissionLevel.Read
import io.typeflows.github.workflow.PermissionLevel.Write
import io.typeflows.github.workflow.Permissions
import io.typeflows.github.workflow.RunsOn.Companion.UBUNTU_LATEST
import io.typeflows.github.workflow.Secrets
import io.typeflows.github.workflow.StrExp
import io.typeflows.github.workflow.Workflow
import io.typeflows.github.workflow.step.RunCommand
import io.typeflows.github.workflow.step.UseAction
import io.typeflows.github.workflow.step.marketplace.Checkout
import io.typeflows.github.workflow.step.marketplace.SetupGradle
import io.typeflows.github.workflow.trigger.Branches
import io.typeflows.github.workflow.trigger.Paths
import io.typeflows.github.workflow.trigger.PullRequest
import io.typeflows.github.workflow.trigger.Push
import io.typeflows.util.Builder
import org.http4k.typeflows.GithubActionConstants.CHECKOUT
import org.http4k.typeflows.GithubActionConstants.SETUP_GRADLE
import workflows.Actions.BUILDNOTE
import workflows.Actions.CODECOV
import workflows.Actions.CREATE_GITHUB_APP_TOKEN
import workflows.Actions.DEPENDENCY_REVIEW
import workflows.Actions.JUNIT_REPORT
import workflows.Actions.SetupJavaAction
import workflows.Actions.WRAPPER_VALIDATION
import workflows.Standards.MAIN_REPO

class Build : Builder<Workflow> {
    override fun build() = Workflow("build-http4k") {
        displayName = "Build"
        on += Push {
            branches = Branches.Only("master", "ee", "lts")
            paths = Paths.Ignore("**/*.md")
        }

        on += PullRequest {
            branches = Branches.Ignore("dependency-update")
            paths = Paths.Ignore("**/*.md")
        }

        permissions = Permissions(Contents to Read)

        jobs += Job("build", UBUNTU_LATEST) {
            permissions = Permissions(Contents to Read, Checks to Write)
            env["BUILDNOTE_API_KEY"] = Secrets.string("BUILDNOTE_API_KEY")
            env["BUILDNOTE_GITHUB_JOB_NAME"] = "build"

            steps += Checkout(CHECKOUT) {
                // required by release_tag.sh to correctly identify files changed in the last commit
                fetchDepth = 2
                // required by release_tag.sh to allow pushing with another credentials so other workflows are triggered
                persistCredentials = false
            }

            steps += UseAction(WRAPPER_VALIDATION) {
                name = "Validate Gradle wrapper"
            }

            // block PRs that introduce vulnerable or disallowed dependencies (PR events only)
            steps += UseAction(DEPENDENCY_REVIEW) {
                name = "Dependency review"
                condition = StrExp.of("github.event_name").isEqualTo("pull_request")
                with["fail-on-severity"] = "high"
            }

            steps += SetupJavaAction

            steps += SetupGradle(SETUP_GRADLE) {
                with["cache-read-only"] = StrExp.of("github.event_name").notEqualTo("push")
            }

            steps += RunCommand("bin/build_ci.sh") {
                name = "Build"
                timeoutMinutes = 120
                env["HONEYCOMB_API_KEY"] = Secrets.string("HONEYCOMB_API_KEY")
                env["HONEYCOMB_DATASET"] = Secrets.string("HONEYCOMB_DATASET")
            }

            steps += UseAction(CODECOV) {
                name = "Upload coverage to Codecov"
                condition = GitHub.repository.isEqualTo(MAIN_REPO)
                with["token"] = Secrets.string("CODECOV_UPLOAD_TOKEN")
                with["slug"] = MAIN_REPO
                with["files"] = "build/reports/jacoco/test/jacocoRootReport.xml"
                with["disable_search"] = "true"
            }

            steps += UseAction(BUILDNOTE) {
                name = "Buildnote"
                condition = always()
                continueOnError = true
            }

            steps += UseAction(JUNIT_REPORT) {
                name = "Publish Test Report"
                condition = always()
                with["report_paths"] = "**/build/test-results/test/TEST-*.xml"
                with["github_token"] = Secrets.GITHUB_TOKEN
                with["check_annotations"] = "true"
                // create a separate check: updating the job's own check run fails with HttpError, which would skip the release step
                with["update_check"] = "false"
            }

            steps += UseAction(CREATE_GITHUB_APP_TOKEN) {
                name = "Generate release token"
                id = "release-token"
                condition = isReleaseBranchPush
                with["app-id"] = Secrets.string("RELEASE_APP_ID")
                with["private-key"] = Secrets.string("RELEASE_APP_PRIVATE_KEY")
            }

            steps += RunCommand(
                $"""
                git config user.name github-actions
                git config user.email github-actions@github.com
                git remote set-url origin https://x-access-token:${'$'}{{ steps.release-token.outputs.token }}@github.com/${'$'}{GITHUB_REPOSITORY}.git
                bin/release_tag.sh
            """.trimIndent()
            ) {
                name = "Release (if required)"
                condition = isReleaseBranchPush
                env["GH_TOKEN"] = $$"${{ steps.release-token.outputs.token }}"
            }
        }
    }
}

private val isReleaseBranchPush = StrExp.of("github.event_name").isEqualTo("push")

