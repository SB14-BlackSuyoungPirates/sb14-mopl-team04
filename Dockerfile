FROM eclipse-temurin:25-jdk AS builder
WORKDIR /app
# 라이브러리 목록 변경 없을 시 재다운로드 없이 빠르게 빌드하기 위해 먼저 받아 둠
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN chmod +x ./gradlew \
    && printf '%s\n' \
        'allprojects { afterEvaluate { tasks.register("downloadDependencies") { doLast { [configurations.compileClasspath, configurations.runtimeClasspath, configurations.annotationProcessor].each { it.files } } } } }' \
        > /tmp/deps.init.gradle \
    && ./gradlew -I /tmp/deps.init.gradle downloadDependencies --no-daemon \
    && rm -f /tmp/deps.init.gradle
COPY lombok.config ./
COPY config config
COPY src src
RUN ./gradlew bootJar -x test --no-daemon --offline

FROM eclipse-temurin:25-jre
WORKDIR /app
# 보안을 위해 관리자(root) 권한 없이, 앱 전용 일반 사용자(spring)로 실행
RUN addgroup --system spring && adduser --system --ingroup spring spring
COPY --from=builder --chown=spring:spring /app/build/libs/*-SNAPSHOT.jar app.jar
RUN mkdir -p /app/logs && chown spring:spring /app/logs
USER spring:spring
# 힙 크기 등을 바꿀 때 JVM_OPTS만 넣으면 됨 (기본은 비어 있음)
ENV JVM_OPTS=""
# 컨테이너 기본 시간대가 UTC라 시각·날짜 경계가 한국 시간과 어긋나지 않게 맞춤
# exec로 java가 종료 신호(SIGTERM)를 직접 받아 정상 종료되게 함
ENTRYPOINT ["sh", "-c", "exec java -XX:MaxRAMPercentage=70 $JVM_OPTS -Duser.timezone=Asia/Seoul -jar app.jar"]
