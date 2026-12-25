package me.mustik.board;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Statistic;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

import java.io.File;
import java.io.IOException;
import java.util.Locale;

public class MustikScorsBoard extends JavaPlugin {

    private static final TextColor ORANGE = TextColor.color(0xFF8000);

    private enum Rank {
        PLAYER("Player", 0xAAAAAA),
        COPPER("Copper", 0xE77C56),
        IRON("Iron", 0xE8E8E8),
        EMERALD("Emerald", 0x17DD62),
        DIAMOND("Diamond", 0x4AEDD9),
        AMETHYST("Amethyst", 0xB36BFF),
        MODER("Moder", 0x5599FF),
        ADMIN("Admin", 0xFF4444);

        final String title;
        final int color;

        Rank(String title, int color) {
            this.title = title;
            this.color = color;
        }
    }

    private File dataFile;
    private YamlConfiguration data;
    // ранги берём из файла плагина MustikDonate
    private File ranksFile;
    private long ranksModified;
    private YamlConfiguration ranks = new YamlConfiguration();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        dataFile = new File(getDataFolder(), "players.yml");
        data = YamlConfiguration.loadConfiguration(dataFile);
        ranksFile = new File(getDataFolder().getParentFile(), "MustikDonate/players.yml");
        getServer().getScheduler().runTaskTimer(this, () -> {
            if (ranksFile.lastModified() != ranksModified) {
                ranksModified = ranksFile.lastModified();
                ranks = YamlConfiguration.loadConfiguration(ranksFile);
            }
            Bukkit.getOnlinePlayers().forEach(this::updateBoard);
        }, 20L, 20L);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        return setStat(sender, args);
    }

    private String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private Rank rankOf(String key) {
        Rank best = permanentRank(key);
        for (Rank rank : Rank.values()) {
            if (rank.ordinal() > best.ordinal()
                    && ranks.getLong(key + ".temp." + rank.name()) > System.currentTimeMillis()) best = rank;
        }
        return best;
    }

    private Rank permanentRank(String key) {
        try {
            return Rank.valueOf(ranks.getString(key + ".rank", "PLAYER"));
        } catch (IllegalArgumentException e) {
            return Rank.PLAYER;
        }
    }

    private void saveData() {
        try {
            data.save(dataFile);
        } catch (IOException e) {
            getLogger().severe("Не удалось сохранить players.yml: " + e.getMessage());
        }
    }

    // ---------- скорборд ----------

    private void updateBoard(Player p) {
        Scoreboard board = p.getScoreboard();
        if (board.getObjective("mustik") == null) {
            board = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective created = board.registerNewObjective("mustik", Criteria.DUMMY,
                    Component.text(getConfig().getString("board-title", "MustikScorsBoard"), ORANGE));
            created.setDisplaySlot(DisplaySlot.SIDEBAR);
            created.numberFormat(NumberFormat.blank());
            p.setScoreboard(board);
        }
        Objective o = board.getObjective("mustik");
        String k = key(p.getName());
        Rank rank = rankOf(k);

        line(o, 10, row("Ник: ", p.getName(), ORANGE));
        line(o, 9, row("Ранг: ", rank.title, TextColor.color(rank.color)));
        line(o, 8, row("Клан: ", data.getString(k + ".clan", "Без клана"), ORANGE));
        line(o, 7, row("У/С: ", p.getStatistic(Statistic.PLAYER_KILLS) + "/"
                + p.getStatistic(Statistic.DEATHS), ORANGE));
        line(o, 6, Component.empty());
        line(o, 5, row("Баланс: ", data.getLong(k + ".balance") + " ₪", ORANGE));
        line(o, 4, row("Рилликов: ", data.getLong(k + ".rilliks") + " ₽", ORANGE));
        line(o, 3, row("Ромашки: ", data.getLong(k + ".romashki") + " ✿", ORANGE));
        line(o, 2, Component.empty());
        line(o, 1, row("Пинг: ", p.getPing() + " ms", ORANGE));
    }

    private Component row(String label, String value, TextColor color) {
        return Component.text("┃ ", ORANGE)
                .append(Component.text(label, NamedTextColor.WHITE))
                .append(Component.text(value, color));
    }

    private void line(Objective o, int number, Component text) {
        Score score = o.getScore("line" + number);
        score.setScore(number);
        score.customName(text);
    }

    private boolean setStat(CommandSender sender, String[] args) {
        if (!sender.hasPermission("mustikboard.admin")) {
            sender.sendMessage("Нет прав.");
            return true;
        }
        if (args.length != 3 || !args[0].matches("[A-Za-z0-9_]{1,16}")) return false;
        String field = args[1].toLowerCase(Locale.ROOT);
        String path = key(args[0]) + "." + field;
        if (field.equals("clan") && args[2].length() <= 16) {
            data.set(path, args[2].equalsIgnoreCase("none") ? null : args[2]);
        } else if ((field.equals("balance") || field.equals("rilliks") || field.equals("romashki"))
                && args[2].matches("\\+?\\d{1,12}")) {
            // +500 прибавляет, 500 устанавливает
            long old = args[2].startsWith("+") ? data.getLong(path) : 0;
            data.set(path, old + Long.parseLong(args[2].replace("+", "")));
        } else {
            return false;
        }
        saveData();
        sender.sendMessage("Сохранено.");
        return true;
    }
}
