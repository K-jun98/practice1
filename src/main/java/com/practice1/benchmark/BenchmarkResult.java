package com.practice1.benchmark;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class BenchmarkResult {
    private String protocol;
    private int connections;
    private long baselineMemoryBytes;
    private long duringMemoryBytes;
    private long afterMemoryBytes;
    private long memoryDeltaBytes;
    private int baselineThreads;
    private int duringThreads;
    private int afterThreads;
    private int threadDelta;
    private long perConnectionMemoryBytes;

    public double getBaselineMemoryMB() { return baselineMemoryBytes / 1048576.0; }
    public double getDuringMemoryMB() { return duringMemoryBytes / 1048576.0; }
    public double getAfterMemoryMB() { return afterMemoryBytes / 1048576.0; }
    public double getMemoryDeltaMB() { return memoryDeltaBytes / 1048576.0; }
    public double getPerConnectionMemoryKB() { return perConnectionMemoryBytes / 1024.0; }
}
