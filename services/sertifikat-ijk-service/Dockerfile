# Image runtime sertifikat-ijk-service – dibangun oleh BuildConfig OpenShift (binary build), lihat docs/06-OPENSHIFT.md.
# JAR dibangun di laptop; scripts/ocp/build.sh menyalinnya menjadi target/app.jar sebelum upload.
# Base image di-override BuildConfig ke ImageStream eclipse-temurin:21-jre (diimpor sekali oleh bootstrap).
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/app.jar /app/app.jar
ENV TZ=Asia/Jakarta \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/./urandom"
EXPOSE 8082
# OpenShift menjalankan container dengan UID acak (grup 0): aplikasi hanya boleh menulis ke /tmp.
USER 1001
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
