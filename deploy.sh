#!/bin/bash

# 确保脚本在错误时退出
set -e

echo "开始部署文档检查系统..."

# 1. 构建项目
echo "正在构建项目..."
./mvnw clean package -DskipTests

# 2. 停止并删除旧容器（如果存在）
echo "正在清理旧容器..."
docker-compose down || true

# 3. 构建新镜像
echo "正在构建新镜像..."
docker-compose build

# 4. 启动新容器
echo "正在启动新容器..."
docker-compose up -d

# 5. 检查容器状态
echo "检查容器状态..."
docker-compose ps

echo "部署完成！"
echo "应用已启动，可以通过 http://localhost:8080 访问" 