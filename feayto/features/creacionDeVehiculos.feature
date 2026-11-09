# language: es

Característica: Creación de vehículos
  Como empleado de ayuntamiento
  Quiero crear vehículos
  Para poder asignarlos después a mi municipio

  # Precondición común: usuario con sesión válida generada mediante Login
  Antecedentes:
    Dado que el usuario ha iniciado sesión correctamente

  Escenario: Ir a crear vehículos
    Cuando pulsa el botón "Crear vehículos"
    Entonces se muestra la pantalla de creación de vehículos

  # bealquileres valida el token con beusu antes de crear (RT-AUT-02)
  Escenario: Crear vehículos
    Cuando pulsa el botón "Crear vehículos"
    Y crea 2 vehículos
    Entonces la lista de vehículos tiene 2 vehículos más

  Escenario: No se pueden crear más de 5 vehículos a la vez
    Cuando pulsa el botón "Crear vehículos"
    Y crea 6 vehículos
    Entonces se informa de que se admiten como máximo 5 vehículos
