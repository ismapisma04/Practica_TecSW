#!/usr/bin/env bash
# Prueba de rendimiento (sección 12.2): prepara los datos y lanza JMeter sin GUI.
#   ./perf/ejecutar.sh [hilos]          (por defecto 20)
# Deja en perf/resultados/<fecha>/ el .jtl y el informe HTML (index.html).
# JMETER: ruta al binario de JMeter (por defecto, jmeter del PATH o ~/apache-jmeter-5.6.3).
set -euo pipefail

DIR="$(cd "$(dirname "$0")" && pwd)"
HILOS="${1:-20}"
JMETER="${JMETER:-$(command -v jmeter || echo "$HOME/apache-jmeter-5.6.3/bin/jmeter")}"
SALIDA="$DIR/resultados/$(date +%Y%m%d-%H%M%S)"

[ -x "$JMETER" ] || { echo "No encuentro JMeter. Indica su ruta con JMETER=/ruta/a/jmeter"; exit 1; }

# JMeter 5.6.3 trae Groovy 3, que no funciona con Java 25 (las aserciones JSR223 fallarían).
# Se usa Java 21 para JMeter (los backends pueden seguir en Java 25).
if [ -z "${JMETER_JAVA_HOME:-}" ] && [ -d /usr/lib/jvm/java-21-openjdk-amd64 ]; then
  JMETER_JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
fi
[ -n "${JMETER_JAVA_HOME:-}" ] && export JAVA_HOME="$JMETER_JAVA_HOME" PATH="$JMETER_JAVA_HOME/bin:$PATH"

echo "== 1. Preparando datos ($HILOS ciudadanos y $HILOS bicis)"
python3 "$DIR/preparar_datos.py" --ciudadanos "$HILOS" --bicis "$HILOS"

echo "== 2. JMeter: $HILOS ciudadanos alquilando bicis al azar a la vez"
mkdir -p "$SALIDA"
"$JMETER" -n -t "$DIR/alquiler-concurrente.jmx" -Jhilos="$HILOS" \
  -l "$SALIDA/resultados.jtl" -e -o "$SALIDA/informe" -j "$SALIDA/jmeter.log"

echo
grep -h "Alquileres correctos" "$SALIDA/jmeter.log" | sed 's/.*INFO [^:]*: //' || true
echo "Informe HTML: $SALIDA/informe/index.html"
