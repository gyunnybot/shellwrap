package com.gyunnybot.shellwrap_server.analysis.stats.util;

import java.util.*;

/**
 * 서브커맨드 사전.
 * 명령어별로 인식할 서브커맨드 목록을 정의한다.
 * compare key 추출 시 서브커맨드만 유지하고 인자는 제외한다.
 */
public final class SubcommandDictionary {

    private static final Map<String, Set<String>> SUBCOMMANDS = new HashMap<>();

    static {
        // Git
        SUBCOMMANDS.put("git", Set.of(
                "add", "commit", "push", "pull", "fetch", "merge", "rebase",
                "checkout", "switch", "branch", "status", "diff", "log", "show",
                "stash", "clone", "init", "remote", "reset", "revert", "cherry-pick",
                "tag", "bisect", "blame", "clean", "config", "describe", "grep",
                "mv", "rm", "restore", "worktree", "submodule", "archive", "bundle",
                "gc", "fsck", "prune", "reflog", "rev-parse", "ls-files", "ls-tree"
        ));

        // Docker
        SUBCOMMANDS.put("docker", Set.of(
                "run", "exec", "build", "pull", "push", "images", "ps", "stop",
                "start", "restart", "rm", "rmi", "logs", "inspect", "network",
                "volume", "system", "compose", "login", "logout", "tag", "save",
                "load", "export", "import", "commit", "diff", "events", "history",
                "info", "version", "attach", "cp", "create", "kill", "pause",
                "unpause", "port", "rename", "stats", "top", "update", "wait"
        ));

        // Docker Compose (docker compose 또는 docker-compose)
        SUBCOMMANDS.put("docker compose", Set.of(
                "up", "down", "start", "stop", "restart", "build", "pull", "push",
                "logs", "ps", "exec", "run", "rm", "config", "create", "events",
                "images", "kill", "pause", "unpause", "port", "top", "version"
        ));

        // kubectl (서브커맨드 + 리소스 타입)
        SUBCOMMANDS.put("kubectl", Set.of(
                // 서브커맨드
                "get", "describe", "create", "apply", "delete", "edit", "logs",
                "exec", "port-forward", "proxy", "run", "expose", "scale",
                "autoscale", "rollout", "set", "explain", "config", "cluster-info",
                "top", "cordon", "uncordon", "drain", "taint", "label", "annotate",
                "patch", "replace", "wait", "attach", "cp", "auth", "debug",
                "diff", "kustomize", "api-resources", "api-versions", "version",
                // 리소스 타입 (단수/복수)
                "pod", "pods", "po",
                "deployment", "deployments", "deploy",
                "service", "services", "svc",
                "node", "nodes", "no",
                "namespace", "namespaces", "ns",
                "configmap", "configmaps", "cm",
                "secret", "secrets",
                "ingress", "ingresses", "ing",
                "persistentvolume", "persistentvolumes", "pv",
                "persistentvolumeclaim", "persistentvolumeclaims", "pvc",
                "statefulset", "statefulsets", "sts",
                "daemonset", "daemonsets", "ds",
                "replicaset", "replicasets", "rs",
                "job", "jobs",
                "cronjob", "cronjobs", "cj",
                "event", "events", "ev",
                "all"
        ));

        // npm (서브커맨드 + 흔한 스크립트 이름)
        SUBCOMMANDS.put("npm", Set.of(
                // 내장 명령
                "install", "uninstall", "update", "run", "start", "test", "build",
                "publish", "pack", "link", "init", "version", "view", "search",
                "info", "outdated", "ls", "prune", "dedupe", "audit", "fund",
                "ci", "cache", "config", "token", "login", "logout", "whoami",
                "exec", "explore", "explain", "doctor", "ping", "prefix", "root",
                "completion", "help", "hook",
                // 흔한 npm run 스크립트
                "dev", "serve", "lint", "format", "clean", "watch", "deploy",
                "typecheck", "check", "prebuild", "postbuild", "pretest", "posttest"
        ));

        // yarn
        SUBCOMMANDS.put("yarn", Set.of(
                "add", "remove", "install", "run", "start", "test", "build",
                "publish", "link", "init", "version", "info", "outdated", "list",
                "audit", "cache", "config", "login", "logout", "global", "upgrade",
                "upgrade-interactive", "workspaces", "why", "import"
        ));

        // pip
        SUBCOMMANDS.put("pip", Set.of(
                "install", "uninstall", "freeze", "list", "show", "search",
                "download", "wheel", "hash", "check", "config", "cache", "debug"
        ));

        // python
        SUBCOMMANDS.put("python", Set.of());
        SUBCOMMANDS.put("python3", Set.of());

        // gradlew
        SUBCOMMANDS.put("./gradlew", Set.of(
                "build", "clean", "test", "check", "assemble", "jar", "bootJar",
                "bootRun", "classes", "compileJava", "compileTestJava", "processResources",
                "dependencies", "tasks", "projects", "properties", "wrapper",
                "publish", "publishToMavenLocal", "init", "help"
        ));

        // aws
        SUBCOMMANDS.put("aws", Set.of(
                "s3", "ec2", "iam", "lambda", "rds", "dynamodb", "sqs", "sns",
                "cloudformation", "cloudwatch", "ecs", "eks", "ecr", "ssm",
                "secretsmanager", "sts", "kms", "route53", "elasticache", "redshift",
                "configure", "help"
        ));

        // SSH 및 원격 접속
        SUBCOMMANDS.put("ssh", Set.of());
        SUBCOMMANDS.put("scp", Set.of());
        SUBCOMMANDS.put("rsync", Set.of());

        // 편집기
        SUBCOMMANDS.put("vim", Set.of());
        SUBCOMMANDS.put("nvim", Set.of());
        SUBCOMMANDS.put("code", Set.of());
        SUBCOMMANDS.put("nano", Set.of());
    }

    private SubcommandDictionary() {
    }

    /**
     * 명령어의 서브커맨드 집합을 반환한다.
     * 등록되지 않은 명령어는 빈 집합을 반환한다.
     */
    public static Set<String> getSubcommands(String command) {
        return SUBCOMMANDS.getOrDefault(command, Set.of());
    }

    /**
     * 주어진 토큰이 명령어의 서브커맨드인지 확인한다.
     */
    public static boolean isSubcommand(String command, String token) {
        Set<String> subs = SUBCOMMANDS.get(command);
        return subs != null && subs.contains(token);
    }

    /**
     * 정규화된 명령어에서 비교 키를 추출한다.
     * 명령어 + 서브커맨드만 유지하고, 옵션(-로 시작)과 인자는 제외한다.
     *
     * 예시:
     * - "git push origin <ARG>" → "git push"
     * - "docker compose -f <PATH> up -d" → "docker compose up"
     * - "kubectl get pods --all-namespaces" → "kubectl get pods"
     */
    public static String extractCompareKey(String normalized) {
        if (normalized == null || normalized.isBlank()) {
            return "";
        }

        String[] tokens = normalized.split("\\s+");
        if (tokens.length == 0) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        String currentCommand = null;
        boolean inSubcommandChain = true;

        for (String token : tokens) {
            // 옵션과 자리표시자는 스킵
            if (token.startsWith("-") || token.startsWith("<")) {
                continue;
            }

            if (currentCommand == null) {
                // 첫 번째 유효한 토큰은 명령어 이름
                currentCommand = token;
                sb.append(token);
                continue;
            }

            // docker compose 같은 복합 명령어 처리
            String combinedCommand = currentCommand + " " + token;
            if (SUBCOMMANDS.containsKey(combinedCommand)) {
                currentCommand = combinedCommand;
                sb.append(" ").append(token);
                continue;
            }

            // 서브커맨드 체인 처리
            if (inSubcommandChain && isSubcommand(currentCommand, token)) {
                sb.append(" ").append(token);
            } else {
                // 서브커맨드가 아니면 체인 종료
                inSubcommandChain = false;
            }
        }

        return sb.toString();
    }
}
