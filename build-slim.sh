#!/bin/bash
# 本地构建老师播客 debug APK（VM 内，不等 GitHub Actions）
# 审批说明：Gradle/Kotlin daemon 无官方固定端口配置（端口随机）。
# 对策：daemon 常驻复用（org.gradle.daemon=true，空闲3小时）+
# GRADLE_DAEMON_BIND_ADDRESS=::1（IPv6回环，首次连接批准后后续复用同一daemon不再弹卡）+
# Kotlin 同进程编译（无 Kotlin compile daemon）+
# 本地转发代理 ::1:18080（daemon 经它下载依赖，避免直连出口代理被reset）。
set -e
cd "$(dirname "$0")/android"
export JAVA_HOME="$HOME/workspace/tools/jdk"
export ANDROID_HOME="$HOME/workspace/tools/android-sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export GRADLE_USER_HOME="$HOME/workspace/tools/gradle-home"
export GRADLE_DAEMON_BIND_ADDRESS=::1
echo "sdk.dir=$ANDROID_HOME" > local.properties
# 确保本地转发代理在跑
if ! python3 -c "import socket; s=socket.socket(socket.AF_INET6); s.settimeout(2); s.connect(('::1',18080))" 2>/dev/null; then
  nohup python3 ../local-proxy.py > /tmp/local-proxy.log 2>&1 &
  sleep 1
fi
"$HOME/workspace/tools/gradle/gradle-9.9.2/bin/gradle" assembleRelease --offline \
  --max-workers=1 \
  -Dorg.gradle.jvmargs="-Xmx1400m -Dfile.encoding=UTF-8" \
  -Dkotlin.compiler.execution.strategy=in-process \
  --console=plain
APK=app/build/outputs/apk/release/app-release.apk
cp "$APK" ../老师播客-v0.3.0.apk
ls -lh ../老师播客-v0.3.0.apk
