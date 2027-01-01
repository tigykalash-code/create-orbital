package dev.tigykalash.createorbital.space;

import com.mojang.brigadier.context.CommandContext;
import dev.tigykalash.createorbital.space.CelestialSystem.Body;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Locale;

import static com.mojang.brigadier.arguments.StringArgumentType.getString;
import static com.mojang.brigadier.arguments.StringArgumentType.word;

/** Read-only in-game inspection commands for the Orbital celestial catalogue. */
public final class CelestialSystemCommands {
    private CelestialSystemCommands() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(CelestialSystemCommands::onRegisterCommands);
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("orbital")
                .then(Commands.literal("system")
                        .executes(CelestialSystemCommands::listBodies)
                        .then(Commands.argument("body", word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        CelestialSystem.BODIES.stream().map(Body::id).toList(), builder))
                                .executes(CelestialSystemCommands::inspectBody)))
                .then(Commands.literal("research")
                        .executes(CelestialSystemCommands::listResearch))
                .then(Commands.literal("satellites")
                        .executes(CelestialSystemCommands::listSatellites)
                        .then(Commands.literal("remove")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.argument("id", word())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                OrbitalSatelliteSavedData.get(context.getSource().getLevel())
                                                        .all().stream()
                                                        .map(OrbitalSatelliteSavedData.Satellite::id).toList(),
                                                builder))
                                        .executes(CelestialSystemCommands::removeSatellite)))));
    }

    private static int listBodies(CommandContext<CommandSourceStack> context) {
        long gameTime = context.getSource().getLevel().getGameTime();
        context.getSource().sendSuccess(
                () -> Component.literal("Система Create: Orbital — игровая карта, время: " + gameTime), false);
        for (Body body : CelestialSystem.BODIES) {
            String parent = body.parentId() == null ? "центр системы" : body.parentId();
            String orbit = body.isStar() ? "центральное тело"
                    : String.format(Locale.ROOT, "%.0f u / %.1f d",
                            body.orbitalRadius(), body.orbitalPeriodTicks() / 24_000.0D);
            context.getSource().sendSuccess(() -> Component.literal(
                    body.id() + " | " + body.nameRu() + " | " + body.type()
                            + " | " + parent + " | " + orbit), false);
        }
        context.getSource().sendSuccess(
                () -> Component.literal("Подробности: /orbital system <body>"), false);
        return CelestialSystem.BODIES.size();
    }


    private static int listResearch(CommandContext<CommandSourceStack> context) {
        PlanetaryResearchSavedData research = PlanetaryResearchSavedData.get(context.getSource().getLevel());
        context.getSource().sendSuccess(() -> Component.literal(
                "Журнал исследований: " + research.surveyedCount() + "/"
                        + PlanetaryResearchSimulation.surveyableBodyCount() + " доступных твёрдых тел; "
                        + research.landmarkSurveyCount() + " найденных объектов"), false);
        if (research.surveyedBodies().isEmpty()
                && research.landmarkSurveyors().isEmpty()
                && research.analyzedLandmarkSurveyors().isEmpty()) {
            context.getSource().sendSuccess(() -> Component.literal(
                    "Пока нет записей. Используй сканер и лабораторный анализатор на планетарных находках."), false);
            return 0;
        }
        for (String id : research.surveyedBodies()) {
            Body body = CelestialSystem.findBody(id).orElse(null);
            if (body == null) continue;
            String surveyor = research.firstSurveyors().getOrDefault(id, "unknown");
            context.getSource().sendSuccess(() -> Component.literal(
                    "✓ " + body.nameRu() + " [" + id + "] — первый исследователь: " + surveyor), false);
        }
        for (var entry : research.landmarkSurveyors().entrySet()) {
            int separator = entry.getKey().indexOf('/');
            if (separator <= 0) continue;
            String bodyId = entry.getKey().substring(0, separator);
            String landmarkId = entry.getKey().substring(separator + 1);
            int radius = CelestialSystem.findBody(bodyId)
                    .map(body -> PlanetVisualScale.radiusFor(body.id(), body.physicalRadius())).orElse(0);
            String name = PlanetarySurfaceFeatureSimulation.findLandmark(bodyId, landmarkId, radius)
                    .map(PlanetarySurfaceFeatureSimulation.Landmark::nameRu).orElse(landmarkId);
            String bodyName = CelestialSystem.findBody(bodyId).map(Body::nameRu).orElse(bodyId);
            context.getSource().sendSuccess(() -> Component.literal(
                    "  • " + bodyName + " — " + name + " — первый исследователь: " + entry.getValue()), false);
        }
        for (var entry : research.analyzedLandmarkSurveyors().entrySet()) {
            int separator = entry.getKey().indexOf('/');
            if (separator <= 0) continue;
            String bodyId = entry.getKey().substring(0, separator);
            String landmarkId = entry.getKey().substring(separator + 1);
            int radius = CelestialSystem.findBody(bodyId)
                    .map(body -> PlanetVisualScale.radiusFor(body.id(), body.physicalRadius())).orElse(0);
            String landmarkName = PlanetarySurfaceFeatureSimulation.findLandmark(bodyId, landmarkId, radius)
                    .map(PlanetarySurfaceFeatureSimulation.Landmark::nameRu).orElse(landmarkId);
            String bodyName = CelestialSystem.findBody(bodyId).map(Body::nameRu).orElse(bodyId);
            context.getSource().sendSuccess(() -> Component.literal(
                    "  ✓ АНАЛИЗ: " + bodyName + " — " + landmarkName
                            + " — аналитик: " + entry.getValue()), false);
        }
        context.getSource().sendSuccess(() -> Component.literal(
                "Завершено лабораторных анализов: " + research.analysisCount()), false);
        return research.surveyedCount() + research.landmarkSurveyCount() + research.analysisCount();
    }


    private static int listSatellites(CommandContext<CommandSourceStack> context) {
        OrbitalSatelliteSavedData data = OrbitalSatelliteSavedData.get(context.getSource().getLevel());
        context.getSource().sendSuccess(() -> Component.literal(
                "Орбитальные спутники: " + data.count() + "/" + OrbitalSatelliteSavedData.MAX_SATELLITES), false);
        if (data.all().isEmpty()) {
            context.getSource().sendSuccess(() -> Component.literal(
                    "Спутников пока нет. Используй комплект развёртывания на низкой орбите."), false);
            return 0;
        }
        for (OrbitalSatelliteSavedData.Satellite satellite : data.all()) {
            String body = CelestialSystem.findBody(satellite.bodyId())
                    .map(Body::nameRu).orElse(satellite.bodyId());
            context.getSource().sendSuccess(() -> Component.literal(
                    satellite.id() + " | " + body + " | оператор: " + satellite.owner()
                            + " | орбита: " + String.format(Locale.ROOT, "%.0f", satellite.orbitRadius()) + " u"), false);
        }
        return data.count();
    }


    private static int removeSatellite(CommandContext<CommandSourceStack> context) {
        String id = getString(context, "id");
        var data = OrbitalSatelliteSavedData.get(context.getSource().getLevel());
        OrbitalSatelliteSavedData.Satellite satellite = data.remove(id).orElse(null);
        if (satellite == null) {
            context.getSource().sendFailure(Component.literal("Спутник не найден: " + id));
            return 0;
        }
        int cleared = SatelliteStructureGenerator.remove(context.getSource().getLevel(), satellite);
        String body = CelestialSystem.findBody(satellite.bodyId())
                .map(Body::nameRu).orElse(satellite.bodyId());
        context.getSource().sendSuccess(() -> Component.literal(
                "Спутник " + satellite.id() + " снят с орбиты " + body
                        + ". Удалено блоков аппарата: " + cleared
                        + ". Осталось спутников: " + data.count()), false);
        return 1;
    }

    private static int inspectBody(CommandContext<CommandSourceStack> context) {
        String id = getString(context, "body");
        Body body = CelestialSystem.findBody(id).orElse(null);
        if (body == null) {
            context.getSource().sendFailure(Component.literal("Неизвестное небесное тело: " + id));
            return 0;
        }

        long gameTime = context.getSource().getLevel().getGameTime();
        CelestialSystem.Position position = CelestialSystem.positionAt(id, gameTime);
        String parent = body.parentId() == null ? "центр системы"
                : CelestialSystem.findBody(body.parentId()).map(Body::nameRu).orElse(body.parentId());
        context.getSource().sendSuccess(() -> Component.literal(
                body.nameRu() + " [" + body.id() + "] — " + body.type()
                        + "; родитель: " + parent
                        + "; радиус орбиты: " + String.format(Locale.ROOT, "%.0f u", body.orbitalRadius())
                        + "; период: " + String.format(Locale.ROOT, "%.1f игровых дней",
                                body.orbitalPeriodTicks() / 24_000.0D)
                        + "; позиция X/Y/Z: " + String.format(Locale.ROOT, "%.1f / %.1f / %.1f",
                                position.x(), position.y(), position.z())), false);
        return 1;
    }
}
