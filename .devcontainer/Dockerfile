FROM mcr.microsoft.com/devcontainers/java:21-bookworm

USER root
RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        build-essential \
        clang \
        cmake \
        llvm-14-dev \
        ninja-build \
        python3 \
        python3-venv \
    && rm -rf /var/lib/apt/lists/*

USER vscode
