# 1단계: JDK로 실행 파일(jar)을 만든다. 테스트는 CI의 build 작업이 따로 실행한다.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# 라이브러리 목록이 그대로면 아래 다운로드 단계를 캐시에서 재사용한다.
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN ./gradlew dependencies --configuration runtimeClasspath --no-daemon -q > /dev/null

COPY src src
RUN ./gradlew bootJar --no-daemon -q
# 라이브러리와 우리 코드를 나눠 담는다. 코드만 바뀌면 작은 층만 새로 받으면 된다.
RUN java -Djarmode=tools -jar build/libs/*.jar extract --layers --launcher --destination extracted

# 2단계: 실행에 필요한 것(JRE + 결과물)만 담는다. 소스 코드와 JDK는 들어가지 않는다.
FROM eclipse-temurin:21-jre
WORKDIR /app

# 서버가 뚫려도 피해를 줄이도록 root가 아닌 사용자로 실행한다.
RUN useradd --system --no-create-home ybsy

COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

USER ybsy
# 비밀 값은 이미지에 넣지 않는다. DB_URL, JWT_SECRET 등은 실행할 때 환경변수로 넘긴다.
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75
EXPOSE 8080
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
