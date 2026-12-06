#!/bin/bash
# Script to download the MediaPipe .task model used by S0PHIA OPS.
# The URL and checksum match DashboardViewModel.MODEL_DOWNLOAD_URL and
# DashboardViewModel.EXPECTED_MODEL_SHA256.
#
# Usage:
#   ./download_gemma3.sh [output_path]
#
# The file name is historical; the script now fetches Qwen2.5-0.5B-Instruct.
# If no output path is given, the model is saved as "model.task" in the current
# directory. You can then push it to the device:
#   adb push model.task /data/local/tmp/model.task
#   adb shell run-as com.sophia.ops cp /data/local/tmp/model.task files/model.task

set -e

MODEL_URL="https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct/resolve/main/Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task"
EXPECTED_SHA256="e608953f169aeb1bd7b9155fec2559825e08453fc209b84eda3a781ed0452fd2"
OUTPUT_PATH="${1:-model.task}"

echo "Downloading Qwen2.5-0.5B-Instruct (int8) MediaPipe task bundle..."
echo "URL: $MODEL_URL"
echo "Output: $OUTPUT_PATH"

if command -v curl &> /dev/null; then
    curl -L -o "$OUTPUT_PATH" "$MODEL_URL"
elif command -v wget &> /dev/null; then
    wget -O "$OUTPUT_PATH" "$MODEL_URL"
else
    echo "Error: Neither curl nor wget is installed." >&2
    exit 1
fi

ACTUAL_SHA256="$(sha256sum "$OUTPUT_PATH" | cut -d' ' -f1)"
echo ""
echo "SHA-256: $ACTUAL_SHA256"
if [ "$ACTUAL_SHA256" != "$EXPECTED_SHA256" ]; then
    echo "Error: checksum does not match $EXPECTED_SHA256" >&2
    exit 1
fi

echo "Checksum verified."
echo ""
echo "To install on device:"
echo "  adb push $OUTPUT_PATH /data/local/tmp/model.task"
echo "  adb shell run-as com.sophia.ops cp /data/local/tmp/model.task files/model.task"
