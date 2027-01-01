package com.gyunnybot.shellwrap_server.analysis.stats;

import java.util.Map;

/**
 * 개발자 유형 판단에 사용되는 분류표.
 * card.md 카드 7의 분류표를 코드로 옮긴 것.
 * 분류나 유형 이름을 수정하려면 이 파일만 고치면 된다.
 */
public final class DeveloperTypeConstants {

    private DeveloperTypeConstants() {
    }

    // === 분류 이름 (한글) ===
    public static final String CAT_VCS = "버전 관리";
    public static final String CAT_INFRA = "컨테이너·인프라";
    public static final String CAT_JS = "JavaScript";
    public static final String CAT_PYTHON = "Python";
    public static final String CAT_JAVA = "Java";
    public static final String CAT_SSH = "원격 접속";
    public static final String CAT_EDITOR = "편집기";

    // === 유형 이름 ===
    public static final String TYPE_VCS = "Git 장인형";
    public static final String TYPE_INFRA = "인프라 지휘관형";
    public static final String TYPE_JS = "패키지 수집가형";
    public static final String TYPE_PYTHON = "파이썬 탐험가형";
    public static final String TYPE_JAVA = "빌드 장인형";
    public static final String TYPE_SSH = "서버 순례자형";
    public static final String TYPE_EDITOR = "에디터 거주자형";
    public static final String TYPE_ALLROUNDER = "올라운더형";

    /**
     * 명령어 → 분류 매핑.
     * card.md 카드 7 분류표 + 추가 명령어.
     */
    public static final Map<String, String> COMMAND_CATEGORIES = Map.ofEntries(
            // 버전 관리
            Map.entry("git", CAT_VCS),
            Map.entry("gh", CAT_VCS),

            // 컨테이너·인프라
            Map.entry("docker", CAT_INFRA),
            Map.entry("kubectl", CAT_INFRA),
            Map.entry("terraform", CAT_INFRA),
            Map.entry("aws", CAT_INFRA),
            Map.entry("podman", CAT_INFRA),
            Map.entry("helm", CAT_INFRA),
            Map.entry("minikube", CAT_INFRA),

            // JavaScript
            Map.entry("npm", CAT_JS),
            Map.entry("yarn", CAT_JS),
            Map.entry("pnpm", CAT_JS),
            Map.entry("node", CAT_JS),
            Map.entry("npx", CAT_JS),
            Map.entry("bun", CAT_JS),
            Map.entry("deno", CAT_JS),

            // Python
            Map.entry("python", CAT_PYTHON),
            Map.entry("python3", CAT_PYTHON),
            Map.entry("pip", CAT_PYTHON),
            Map.entry("pip3", CAT_PYTHON),
            Map.entry("poetry", CAT_PYTHON),
            Map.entry("pipenv", CAT_PYTHON),
            Map.entry("conda", CAT_PYTHON),

            // Java
            Map.entry("java", CAT_JAVA),
            Map.entry("gradle", CAT_JAVA),
            Map.entry("./gradlew", CAT_JAVA),
            Map.entry("mvn", CAT_JAVA),
            Map.entry("./mvnw", CAT_JAVA),

            // 원격 접속
            Map.entry("ssh", CAT_SSH),
            Map.entry("scp", CAT_SSH),
            Map.entry("rsync", CAT_SSH),
            Map.entry("sftp", CAT_SSH),

            // 편집기
            Map.entry("vim", CAT_EDITOR),
            Map.entry("nvim", CAT_EDITOR),
            Map.entry("nano", CAT_EDITOR),
            Map.entry("code", CAT_EDITOR),
            Map.entry("emacs", CAT_EDITOR)
    );

    /**
     * 분류 → 유형 이름 매핑.
     */
    public static final Map<String, String> TYPE_NAMES = Map.of(
            CAT_VCS, TYPE_VCS,
            CAT_INFRA, TYPE_INFRA,
            CAT_JS, TYPE_JS,
            CAT_PYTHON, TYPE_PYTHON,
            CAT_JAVA, TYPE_JAVA,
            CAT_SSH, TYPE_SSH,
            CAT_EDITOR, TYPE_EDITOR
    );
}
