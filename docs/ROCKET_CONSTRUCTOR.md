# Vehicle Assembly Building — 3D-конструктор

Dev 12 добавляет синхронизацию сохранённых чертежей с сервером. В окне K введи UUID своего чертежа и нажми «Загрузить чертёж»: сервер проверит владельца и отправит полный список размещённых компонентов. Пакет ограничивает количество компонентов тем же лимитом 4096, что и реестр.

Dev 11 добавляет интерактивный изометрический viewport без растровых изображений:
- вращение камеры перетаскиванием ЛКМ в области сборки;
- масштабирование колёсиком;
- выбор детали кликом по её маркеру;
- цветовая маркировка ступеней;
- добавление и удаление выбранной детали;
- настройка направления и ступени через серверные команды;
- сетка и оси координат.

## Проверка

1. Открой K.
2. Создай пустой чертёж или шаблон.
3. Введи UUID, полученный в чате.
4. Добавь детали в разных координатах.
5. Вращай камеру и меняй масштаб.
6. Выбирай детали кликом, меняй ступень/ориентацию, удаляй.
7. Запусти «Состав» и «Проверка», перезайди в мир и проверь сохранение.

## Ограничения Dev 12

Существующие серверные placements теперь можно загрузить в окно по UUID; доступ проверяется на сервере, а сохранённый чертёж остаётся источником истины. Новые изменения всё ещё выполняются серверными командами.

Viewport пока рисует схематичные изометрические объёмы, а не настоящие Blockbench mesh. Перетаскивание деталей для размещения и привязка к сетке ещё не реализованы. Следующий этап — загрузка и отрисовка реальной геометрии Blockbench, затем drag-to-place, привязка к сетке и подсветка пересечений.

Физическая сборка Aeronautics/Sable не реализована. До неё нужно подтвердить API установленной версии и сделать интеграционный тест структуры.


## Dev.13 — удобная загрузка и перемещение деталей

- Кнопка загрузки без UUID теперь запрашивает последний сохранённый чертёж текущего игрока.
- Загрузка по UUID по-прежнему поддерживается; сервер проверяет владельца.
- Добавлена команда GUI «Переместить выбранную»: координаты X/Y/Z берутся из полей редактора и сохраняются серверной командой.
- Поворот сразу обновляет локальный предпросмотр; назначение ступени уже обновляло его.
- Важно: viewport всё ещё рисует схематичные проволочные объёмы, а не реальные Blockbench-меши. Это следующий отдельный этап.


## Dev.14 — mouse placement and overlap hints

- Added a separate mouse-move mode in the viewport. Select a part, enable the mode, then drag it to reposition it on the horizontal build plane.
- Movement is snapped to whole block coordinates and clamped to the blueprint editor bounds (-64..64).
- The final position is sent to the authoritative server when the mouse button is released.
- Parts occupying the same X/Y/Z coordinate are highlighted in red as an overlap warning.
- Camera rotation remains available when move mode is disabled.
- This remains a schematic viewport: actual Blockbench mesh rendering is not yet implemented.


## Dev.15 — Blockbench geometry in the VAB viewport

- Approved geometry is now loaded from the original Blockbench source assets at runtime.
- The command capsule, stage separator and payload fairing render their individual cuboid elements in the isometric viewport instead of a single generic placeholder.
- Component placement, camera rotation, zoom, selection, stage tint and move mode remain available.
- The model files are geometry-only and intentionally contain no raster textures. The viewport currently draws their mesh edges; textured shaded rendering and more component mappings are later tasks.
- Unknown component IDs continue to use the simple fallback schematic.


## Dev.16 — геометрические подсказки пересечений

- Красная подсветка в окне VAB теперь проверяет пересечение трёхмерных ограничивающих объёмов, а не только совпадение координат опорных точек.
- Для трёх подключённых Blockbench-моделей границы рассчитываются по их кубоидам и учитывают горизонтальную ориентацию детали.
- Для компонентов без собственной геометрии используется условный объём размером в один блок.
- Касание граней не считается пересечением; красным отмечается только пересечение объёмов с ненулевой глубиной.
- Это визуальная подсказка клиента. Серверная проверка чертежа пока продолжает проверять совпадение координат; физическая проверка формы и стыковки будет отдельным этапом.
