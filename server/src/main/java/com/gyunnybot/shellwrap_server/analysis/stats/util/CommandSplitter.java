package com.gyunnybot.shellwrap_server.analysis.stats.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 정규화된 명령어를 연산자로 분리하는 유틸리티.
 * 공백으로 나눈 토큰이 연산자와 정확히 같을 때만 분리한다.
 */
public final class CommandSplitter {

    /**
     * 파이프라인 연산자 목록.
     * 리다이렉션(2>&1 등)은 포함하지 않는다.
     */
    private static final Set<String> OPERATORS = Set.of("|", "&&", "||", ";", "&", "|&");

    private CommandSplitter() {
    }

    /**
     * 명령어를 연산자로 분리한다.
     *
     * @param normalized 정규화된 명령어
     * @return 분리된 명령어 목록 (각각 앞뒤 공백 제거됨)
     */
    public static List<String> split(String normalized) {
        if (normalized == null || normalized.isBlank()) {
            return List.of();
        }

        String[] tokens = normalized.split("\\s+");
        List<String> commands = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        for (String token : tokens) {
            if (OPERATORS.contains(token)) {
                // 연산자를 만나면 현재까지 누적된 명령어를 저장
                if (!current.isEmpty()) {
                    commands.add(current.toString().trim());
                    current.setLength(0);
                }
            } else {
                // 연산자가 아니면 현재 명령어에 추가
                if (!current.isEmpty()) {
                    current.append(" ");
                }
                current.append(token);
            }
        }

        // 마지막 명령어 저장
        if (!current.isEmpty()) {
            commands.add(current.toString().trim());
        }

        return commands;
    }

    /**
     * 명령어 문자열에서 명령어 이름을 추출한다.
     * sudo, time, nohup, 환경 변수 지정은 건너뛴다.
     *
     * @param command 명령어 문자열 (예: "sudo npm install")
     * @return 명령어 이름 (예: "npm"), 추출 불가 시 null
     */
    public static String extractCommandName(String command) {
        if (command == null || command.isBlank()) {
            return null;
        }

        String[] tokens = command.trim().split("\\s+");
        for (String token : tokens) {
            // 환경 변수 지정 건너뛰기 (VAR=value 형태)
            if (token.contains("=") && !token.startsWith("-")) {
                continue;
            }
            // 접두사 명령어 건너뛰기
            if (isPrefixCommand(token)) {
                continue;
            }
            return token;
        }
        return null;
    }

    /**
     * 명령어 이름이 통계에서 제외되어야 하는지 확인한다.
     * &lt;PATH&gt;, &lt;ARG&gt;로 시작하면 제외.
     */
    public static boolean shouldExclude(String commandName) {
        return commandName == null
                || commandName.startsWith("<PATH>")
                || commandName.startsWith("<ARG>");
    }

    private static boolean isPrefixCommand(String token) {
        return switch (token.toLowerCase()) {
            case "sudo", "time", "nohup", "env", "command", "exec" -> true;
            default -> false;
        };
    }
}
