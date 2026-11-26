# language: es

Característica: Alquilar una bicicleta
  Como ciudadano registrado y con la cuota de alta pagada
  Quiero alquilar una bicicleta en la estación en la que me encuentro
  Para desplazarme hasta otra estación de recarga

  # Los datos se preparan en cada ejecución a través de la API pública de los backends
  # (sin tocar la base de datos a mano), así la prueba es reproducible y reejecutable.
  Antecedentes:
    Dado una estación de recarga con bicicletas activas disponibles y una bicicleta no activa
    Y otra estación del mismo municipio con hueco libre
    Y un ciudadano registrado, con la cuenta confirmada y la cuota de 100 € pagada
    Y que el ciudadano no tiene ninguna bicicleta sin devolver

  # Caso de uso Alquilar, escenario normal (sección 6.2.2)
  # Reglas: RN-ALQ-01, RN-ALQ-02, RN-BIC-01, RN-BIC-04 · Restricciones: RT-LOC-03, RT-AUT-02
  Escenario: Alquilar una bicicleta por parte de un usuario existente
    # Paso 1
    Dado que el ciudadano ha iniciado sesión en feus
    # Paso 2: API Geolocation del navegador
    Cuando el navegador obtiene su ubicación junto a la estación de recarga
    Entonces se le muestra esa estación como la estación en la que se encuentra
    # Paso 3
    Y se muestran las bicicletas disponibles en la estación con su porcentaje de batería
    Y no se ofrece la bicicleta no activa
    # Pasos 4 a 6
    Cuando elige una bicicleta y una estación de destino
    Y pulsa el botón de alquilar
    # Paso 7
    Entonces feus le informa de que puede utilizar la bicicleta
    Y bealquileres registra el alquiler de esa bicicleta a nombre del ciudadano
    Y la bicicleta deja de estar disponible en la estación de origen
    # Paso 8
    Y el simulador ha iniciado la ruta de la bicicleta
