package com.lingxiao.modules.system.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 服务器监控里读取 Linux 可用内存的测试。
 *
 * <p>服务器监控页的「物理内存」在 Linux 上应该用 /proc/meminfo 的 MemAvailable，
 * 和 free 命令的「可用内存」一致；读不到时返回 null，由调用方退回 JDK 的算法。</p>
 */
@DisplayName("ServerMonitorService 可用内存读取")
class ServerMonitorServiceTest {

    @TempDir
    Path dir;

    @Test
    @DisplayName("读取 MemAvailable 并换算成字节")
    void readsMemAvailable() throws Exception {
        Path meminfo = write("MemTotal:        8174000 kB\n"
                + "MemFree:          080000 kB\n"
                + "MemAvailable:    4800000 kB\n"
                + "Buffers:          100000 kB\n");

        Long available = ServerMonitorService.readMemAvailable(meminfo, 8174000L * 1024);

        assertThat(available).isEqualTo(4800000L * 1024);
    }

    @Test
    @DisplayName("可用内存不会超过总内存")
    void clampsToTotal() throws Exception {
        Path meminfo = write("MemAvailable:    9000000 kB\n");

        Long available = ServerMonitorService.readMemAvailable(meminfo, 8174000L * 1024);

        assertThat(available).isEqualTo(8174000L * 1024);
    }

    @Test
    @DisplayName("没有 MemAvailable 这一行时返回 null，交给调用方退回原算法")
    void returnsNullWithoutMemAvailable() throws Exception {
        Path meminfo = write("MemTotal:        8174000 kB\nMemFree:          080000 kB\n");

        assertThat(ServerMonitorService.readMemAvailable(meminfo, 8174000L * 1024)).isNull();
    }

    @Test
    @DisplayName("文件不存在或内容异常时返回 null，不抛异常")
    void returnsNullWhenUnreadable() throws Exception {
        assertThat(ServerMonitorService.readMemAvailable(dir.resolve("missing"), 1024L)).isNull();
        assertThat(ServerMonitorService.readMemAvailable(write("MemAvailable:\n"), 1024L)).isNull();
        assertThat(ServerMonitorService.readMemAvailable(write("MemAvailable:   abc kB\n"), 1024L)).isNull();
        assertThat(ServerMonitorService.readMemAvailable(write("MemAvailable:   100 kB\n"), 0)).isNull();
    }

    private Path write(String content) throws Exception {
        Path file = Files.createTempFile(dir, "meminfo", ".txt");
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
        return file;
    }
}
