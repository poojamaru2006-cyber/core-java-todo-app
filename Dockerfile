FROM eclipse-temurin:17-jdk
WORKDIR /app
COPY . .
RUN javac -cp ".:mysql-connector-java-5.1.49.jar" Task1.java DatabaseHelper.java TodoApp.java
EXPOSE 8080
CMD ["java", "-cp", ".:mysql-connector-java-5.1.49.jar", "TodoApp"]