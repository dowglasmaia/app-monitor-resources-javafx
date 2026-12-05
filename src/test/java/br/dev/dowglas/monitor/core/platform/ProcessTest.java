package br.dev.dowglas.monitor.core.platform;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

class ProcessTest {

    @Test
    void readerDetectsUtf16LittleEndianOutput() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bytes.write(0xFF);
        bytes.write(0xFE);
        bytes.write("Application,ProcessID\r\njogo.exe,42\r\n".getBytes(StandardCharsets.UTF_16LE));
        try (BufferedReader reader = new BufferedReader(LineStreamProcess.openReader(new ByteArrayInputStream(bytes.toByteArray())))) {
            assertThat(reader.readLine()).isEqualTo("Application,ProcessID");
            assertThat(reader.readLine()).isEqualTo("jogo.exe,42");
        }
    }

    @Test
    void readerFallsBackToUtf8AndStripsTheBom() throws Exception {
        byte[] bytes = "﻿olá\n".getBytes(StandardCharsets.UTF_8);
        try (BufferedReader reader = new BufferedReader(LineStreamProcess.openReader(new ByteArrayInputStream(bytes)))) {
            assertThat(LineStreamProcess.stripBom(reader.readLine())).isEqualTo("olá");
        }
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void runnerKillsAProcessThatExceedsTheTimeout() throws Exception {
        long start = System.nanoTime();
        ProcessRunner.Result r = ProcessRunner.run(List.of("ping", "-n", "30", "127.0.0.1"), Duration.ofMillis(400));
        assertThat(r.timedOut()).isTrue();
        assertThat(r.ok()).isFalse();
        assertThat(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)).isLessThan(5_000);
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void runnerReturnsOutput() throws Exception {
        ProcessRunner.Result r = ProcessRunner.run(List.of("cmd", "/c", "echo monitor"), Duration.ofSeconds(5));
        assertThat(r.ok()).isTrue();
        assertThat(r.stdout()).contains("monitor");
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void lineStreamDeliversLinesAndCloseKillsTheProcess() {
        List<String> lines = new CopyOnWriteArrayList<>();
        LineStreamProcess p = new LineStreamProcess("test", List.of("ping", "-t", "127.0.0.1"), lines::add);
        p.start();
        waitUntil(() -> lines.size() >= 2);
        assertThat(p.isRunning()).isTrue();
        p.close();
        assertThat(p.state()).isEqualTo(LineStreamProcess.State.CLOSED);
        assertThat(p.isRunning()).isFalse();
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void childrenJoinTheKillOnCloseJob() throws Exception {
        Process p = new ProcessBuilder("ping", "-n", "30", "127.0.0.1").start();
        try {
            assertThat(ChildProcessJob.assign(p)).isTrue();
        } finally {
            p.destroyForcibly();
        }
    }

    @Test
    void missingExecutableEndsUnavailableWithoutThrowing() {
        LineStreamProcess p = new LineStreamProcess("missing", List.of("definitely-not-a-real-binary-xyz"), l -> { });
        p.start();
        waitUntil(() -> p.state() == LineStreamProcess.State.UNAVAILABLE
                || p.state() == LineStreamProcess.State.BACKOFF || p.state() == LineStreamProcess.State.FAILED);
        p.close();
        assertThat(p.state()).isEqualTo(LineStreamProcess.State.CLOSED);
    }

    private static void waitUntil(BooleanSupplier condition) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("condição não atendida em 10 s");
            }
            Thread.onSpinWait();
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
    }
}
