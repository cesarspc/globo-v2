-- Alinea por tema los registros históricos creados por los generadores mock.

UPDATE interaccion
SET objetivo_pdd = '3. Bogotá confía en su potencial',
    estrategia_pd = 'Estrategia de Internacionalización',
    politica_publica = 'Turismo',
    programa = '3.22. Bogotá, una ciudad de puertas abiertas al mundo',
    ods = '8. Trabajo decente y crecimiento económico'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de turismo sostenible para fortalecer la proyección internacional de Bogotá.'
       OR descripcion LIKE '% acciones de promoción de destino para fortalecer la proyección internacional de Bogotá.'
       OR descripcion LIKE '% acciones de emprendimiento para fortalecer la proyección internacional de Bogotá.');

UPDATE interaccion
SET objetivo_pdd = '5. Bogotá confía en su gobierno',
    estrategia_pd = '¡Bogotá se fortalece con un Gobierno abierto, cercano, eficiente, transparente e íntegro!',
    politica_publica = 'Transparencia',
    programa = '5.36. Innovación Pública para la generación de confianza ciudadana',
    ods = '16. Paz, justicia e instituciones sólidas'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de gobierno abierto para fortalecer la proyección internacional de Bogotá.'
       OR descripcion LIKE '% acciones de participación ciudadana para fortalecer la proyección internacional de Bogotá.'
       OR descripcion LIKE '% acciones de gestión local para fortalecer la proyección internacional de Bogotá.'
       OR descripcion LIKE '% acciones de finanzas públicas para fortalecer la proyección internacional de Bogotá.'
       OR descripcion LIKE '% acciones de obras por impuestos para fortalecer la proyección internacional de Bogotá.');

UPDATE interaccion
SET objetivo_pdd = '3. Bogotá confía en su potencial',
    estrategia_pd = 'Estrategia de Internacionalización',
    politica_publica = 'No aplica',
    programa = '3.22. Bogotá, una ciudad de puertas abiertas al mundo',
    ods = '17. Alianzas para lograr los objetivos'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de diplomacia de ciudad para fortalecer la proyección internacional de Bogotá.'
       OR descripcion LIKE '% acciones de redes de ciudades para fortalecer la proyección internacional de Bogotá.');

UPDATE interaccion
SET objetivo_pdd = '1. Bogotá avanza en su seguridad',
    estrategia_pd = 'Espacio público óptimo y movilidad segura',
    politica_publica = 'Espacio Público',
    programa = '1.06. Movilidad segura e inclusiva',
    ods = '11. Ciudades y comunidades sostenibles'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de seguridad vial para fortalecer la proyección internacional de Bogotá.'
       OR descripcion LIKE '% acciones de transporte público para fortalecer la proyección internacional de Bogotá.');

UPDATE interaccion
SET objetivo_pdd = '4. Bogotá ordena su territorio y avanza en su acción climática',
    estrategia_pd = 'Bogotá le apuesta a un desarrollo urbano-rural integral y sostenible',
    politica_publica = '22. Movilidad Motorizada de Cero y Bajas Emisiones',
    programa = '4.26. Movilidad Sostenible',
    ods = '7. Energía asequible y no contaminante'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de movilidad eléctrica para fortalecer la proyección internacional de Bogotá.');

UPDATE interaccion
SET objetivo_pdd = '1. Bogotá avanza en su seguridad',
    estrategia_pd = 'Convivencia pacífica con confianza, cultura ciudadana y prevención y atención a violencias basadas en género',
    politica_publica = 'Mujeres',
    programa = '1.02. Cero tolerancia a las violencias contra las mujeres y basadas en género',
    ods = '5. Equidad de género'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de autonomía económica de las mujeres para fortalecer la proyección internacional de Bogotá.'
       OR descripcion LIKE '% acciones de prevención de violencias de género para fortalecer la proyección internacional de Bogotá.');

UPDATE interaccion
SET objetivo_pdd = '1. Bogotá avanza en su seguridad',
    estrategia_pd = 'Seguridad y justicia fortalecidas',
    politica_publica = '30. Distrital de Convivencia y Seguridad Ciudadana',
    programa = '1.03. Desmantelamiento de estructuras criminales y delincuenciales con mejores capacidades y activos tecnológicos',
    ods = '16. Paz, justicia e instituciones sólidas'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de convivencia ciudadana para fortalecer la proyección internacional de Bogotá.'
       OR descripcion LIKE '% acciones de prevención del delito para fortalecer la proyección internacional de Bogotá.');

UPDATE interaccion
SET objetivo_pdd = '4. Bogotá ordena su territorio y avanza en su acción climática',
    estrategia_pd = 'Bogotá protege el ambiente y se compromete con la acción climática',
    politica_publica = 'Acción Climatica',
    programa = '4.25. Aumento de la resiliencia al cambio climático y reduccion de la vulnerabilidad',
    ods = '13. Acción por el clima'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de acción climática para fortalecer la proyección internacional de Bogotá.'
       OR descripcion LIKE '% acciones de calidad del aire para fortalecer la proyección internacional de Bogotá.');

UPDATE interaccion
SET objetivo_pdd = '4. Bogotá ordena su territorio y avanza en su acción climática',
    estrategia_pd = 'Bogotá protege el ambiente y se compromete con la acción climática',
    politica_publica = 'Acción Climatica',
    programa = '4.25. Aumento de la resiliencia al cambio climático y reduccion de la vulnerabilidad',
    ods = '15. Vida de ecosistemas terrestres'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de protección de humedales para fortalecer la proyección internacional de Bogotá.'
       OR descripcion LIKE '% acciones de bienestar animal para fortalecer la proyección internacional de Bogotá.');

UPDATE interaccion
SET objetivo_pdd = '4. Bogotá ordena su territorio y avanza en su acción climática',
    estrategia_pd = 'Bogotá le apuesta a un hábitat incluyente',
    politica_publica = 'Hábitat',
    programa = '4.24. Revitalización y renovación urbana y rural con inclusión',
    ods = '11. Ciudades y comunidades sostenibles'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de renovación urbana para fortalecer la proyección internacional de Bogotá.'
       OR descripcion LIKE '% acciones de vivienda incluyente para fortalecer la proyección internacional de Bogotá.');

UPDATE interaccion
SET objetivo_pdd = '2. Bogotá confía en su bien-estar',
    estrategia_pd = '¡Todas y todos con derecho a la misma ciudad!',
    politica_publica = 'Cultura Ciudadana',
    programa = '2.14. Bogotá deportiva, recreativa, artística, patrimonial e intercultural',
    ods = '11. Ciudades y comunidades sostenibles'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de deporte y recreación para fortalecer la proyección internacional de Bogotá.'
       OR descripcion LIKE '% acciones de patrimonio cultural para fortalecer la proyección internacional de Bogotá.');

UPDATE interaccion
SET objetivo_pdd = '2. Bogotá confía en su bien-estar',
    estrategia_pd = '¡Todas y todos con derecho a la misma ciudad!',
    politica_publica = 'Economía Cultural',
    programa = '2.14. Bogotá deportiva, recreativa, artística, patrimonial e intercultural',
    ods = '8. Trabajo decente y crecimiento económico'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de economía creativa para fortalecer la proyección internacional de Bogotá.');

UPDATE interaccion
SET objetivo_pdd = '3. Bogotá confía en su potencial',
    estrategia_pd = 'La educación como derecho y pilar de desarrollo para el presente y el futuro',
    politica_publica = 'Educación',
    programa = '3.16. La educación como eje del potencial humano',
    ods = '4. Educación de calidad'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de educación bilingüe para fortalecer la proyección internacional de Bogotá.'
       OR descripcion LIKE '% acciones de intercambio académico para fortalecer la proyección internacional de Bogotá.');

UPDATE interaccion
SET objetivo_pdd = '2. Bogotá confía en su bien-estar',
    estrategia_pd = '¡Bogotá, una ciudad saludable con bien-estar!',
    politica_publica = 'No aplica',
    programa = '2.10. Salud Pública Integrada e Integral',
    ods = '3. Salud y Bienestar'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de salud pública para fortalecer la proyección internacional de Bogotá.');

UPDATE interaccion
SET objetivo_pdd = '4. Bogotá ordena su territorio y avanza en su acción climática',
    estrategia_pd = 'Bogotá le apuesta a un desarrollo urbano-rural integral y sostenible',
    politica_publica = 'Hábitat',
    programa = '4.23. Ordenamiento territorial sostenible, equlibrado y participativo',
    ods = '11. Ciudades y comunidades sostenibles'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de ordenamiento territorial para fortalecer la proyección internacional de Bogotá.');

UPDATE interaccion
SET objetivo_pdd = '3. Bogotá confía en su potencial',
    estrategia_pd = 'Transformación digital y la innovación, como motor de desarrollo económico y social de Bogotá',
    politica_publica = 'CTI CIENCIA TECNOLOGIA E INNOVACION',
    programa = '3.18. Ciencia, tecnología e innovación-CTel para desarrollar nuestro potencial y promover el de nuestros vecinos regionales',
    ods = '9. Industria, innovación e infraestructura'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de datos para la planeación para fortalecer la proyección internacional de Bogotá.');

UPDATE interaccion
SET objetivo_pdd = '2. Bogotá confía en su bien-estar',
    estrategia_pd = '¡Bogotá, una ciudad con menos pobreza, sin hambre y sin exclusión!',
    politica_publica = 'Migrantes',
    programa = '2.09. Reduccion de formas extremas de exclusion',
    ods = '10. Reducción de las desigualdades'
WHERE responsable LIKE 'Usuario enlace %'
  AND (descripcion LIKE '% acciones de inclusión social para fortalecer la proyección internacional de Bogotá.'
       OR descripcion LIKE '% acciones de atención a población migrante para fortalecer la proyección internacional de Bogotá.');
