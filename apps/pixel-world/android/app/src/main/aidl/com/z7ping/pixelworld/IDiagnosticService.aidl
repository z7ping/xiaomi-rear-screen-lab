package com.z7ping.pixelworld;

// Deliberately no caller-provided commands, paths or arbitrary shell access.
interface IDiagnosticService {
    String collect() = 0;
    void destroy() = 16777114;
}
