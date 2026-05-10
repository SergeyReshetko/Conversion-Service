#!/bin/sh
echo "Ждём MinIO на http://${MINIO_HOST}:${MINIO_PORTS}..."

RETRIES=0
MAX_RETRIES=30

until mc alias set myminio http://${MINIO_HOST}:${MINIO_PORTS} ${MINIO_ROOT_USER} ${MINIO_ROOT_PASSWORD} 2>/dev/null; do
    RETRIES=$((RETRIES+1))
    if [ $RETRIES -ge $MAX_RETRIES ]; then
        echo "❌ MinIO не доступен после $MAX_RETRIES попыток"
        echo "Проверьте: docker logs minio_container"
        exit 1
    fi
    echo "Ожидаем MinIO... ($RETRIES/$MAX_RETRIES)"
    sleep 2
done

echo "✅ MinIO доступен"

echo "Создаём бакет source-bucket..."
mc mb myminio/source-bucket --ignore-existing
mc mb myminio/pdf-bucket --ignore-existing

if [ -d "/files" ] && [ "$(ls -A /files 2>/dev/null)" ]; then
    echo "📁 Найдены файлы в /files:"
    ls -la /files/

    echo "Загружаем файлы..."
    mc cp --recursive /files/* myminio/source-bucket/

    echo "✅ Загрузка завершена!"
    echo "📋 Содержимое бакета source-bucket:"
    mc ls myminio/source-bucket/
else
    echo "⚠️ Папка /files пуста или не существует"
    echo "Создайте папку 'files-to-upload' и положите туда файлы"
fi

echo "Готово!"