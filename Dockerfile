FROM eclipse-temurin:17-jdk AS build
WORKDIR /build
COPY src ./src
COPY lib ./lib
RUN find src -type f -name '*.java' | sort > sources.txt \
    && javac -encoding UTF-8 -cp 'lib/*' -d out @sources.txt

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/out ./out
COPY --from=build /build/lib ./lib
COPY grocerystore-web-main ./grocerystore-web-main
COPY database/hosted-schema.sql database/account-directories.sql ./database/
ENV GROCERY_BIND_HOST=0.0.0.0 GROCERY_SECURE_COOKIES=true
EXPOSE 8080
USER 10001:10001
CMD ["java", "-cp", "out:lib/*", "Main"]
