package com.lingsuankui.codereward;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import net.milkbowl.vault.economy.Economy;

import java.io.*;
import java.util.*;

public class CodeRewardPlugin extends JavaPlugin implements Listener, TabCompleter {

    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private Set<String> codes = new HashSet<>();
    private Economy economy = null;
    private boolean vaultEnabled = false;
    private File codesFile = null;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadConfig();

        codesFile = new File(getDataFolder(), "codes.json");
        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }

        loadCodes();

        vaultEnabled = getConfig().getBoolean("vault.enabled", false);
        if (vaultEnabled) {
            if (setupEconomy()) {
                getLogger().info("Vault 经济系统已连接");
            } else {
                getLogger().warning("Vault 未找到，金币奖励将不可用");
                vaultEnabled = false;
            }
        } else {
            getLogger().info("Vault 经济系统已禁用（可在 config.yml 中开启）");
        }

        getServer().getPluginManager().registerEvents(this, this);
        getCommand("code").setTabCompleter(this);

        getLogger().info("[CodeReward] 插件已启用!");
        getLogger().info("[CodeReward] 当前可用兑换码: " + codes.size() + " 个");
        getLogger().info("[CodeReward] 使用 /code get 生成兑换码");
        getLogger().info("[CodeReward] 使用 /code list 查看未使用兑换码");
        getLogger().info("[CodeReward] 使用 /code <兑换码> 兑换奖励");
    }

    @Override
    public void onDisable() {
        saveCodes();
        getLogger().info("[CodeReward] 插件已禁用!");
    }

    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) return false;
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) return false;
        economy = rsp.getProvider();
        return economy != null;
    }

    private void loadCodes() {
        if (!codesFile.exists()) {
            codes = new HashSet<>();
            return;
        }
        try (Reader reader = new FileReader(codesFile)) {
            java.lang.reflect.Type type = new TypeToken<Set<String>>(){}.getType();
            Set<String> loaded = gson.fromJson(reader, type);
            if (loaded != null) {
                codes = loaded;
            } else {
                codes = new HashSet<>();
            }
            getLogger().info("加载了 " + codes.size() + " 个可用兑换码");
        } catch (IOException e) {
            getLogger().warning("加载兑换码数据失败: " + e.getMessage());
            codes = new HashSet<>();
        }
    }

    private void saveCodes() {
        try (Writer writer = new FileWriter(codesFile)) {
            gson.toJson(codes, writer);
        } catch (IOException e) {
            getLogger().warning("保存兑换码数据失败: " + e.getMessage());
        }
    }

    private String generateCode() {
        Random random = new Random();
        String code;
        int attempts = 0;
        do {
            code = String.format("%08d", random.nextInt(100000000));
            attempts++;
        } while (codes.contains(code) && attempts < 1000);
        return code;
    }

    private void giveReward(Player player) {
        FileConfiguration config = getConfig();

        if (vaultEnabled && economy != null && config.getBoolean("reward.money.enabled", false)) {
            double amount = config.getDouble("reward.money.amount", 100.0);
            economy.depositPlayer(player, amount);
            player.sendMessage(ChatColor.GREEN + "获得 " + amount + " 金币!");
        }

        if (config.getBoolean("reward.items.enabled", true)) {
            String materialName = config.getString("reward.items.material", "DIAMOND");
            int amount = config.getInt("reward.items.amount", 5);
            try {
                Material mat = Material.valueOf(materialName.toUpperCase());
                ItemStack item = new ItemStack(mat, amount);
                player.getInventory().addItem(item);
                String displayName = config.getString("reward.items.display_name", materialName);
                player.sendMessage(ChatColor.GREEN + "获得 " + amount + " 个 " + displayName + "!");
            } catch (IllegalArgumentException e) {
                getLogger().warning("无效的物品类型: " + materialName);
            }
        }

        if (config.getBoolean("reward.commands.enabled", false)) {
            List<String> commands = config.getStringList("reward.commands.list");
            for (String cmd : commands) {
                String formattedCmd = cmd.replace("%player%", player.getName());
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), formattedCmd);
            }
            player.sendMessage(ChatColor.GREEN + "已执行额外奖励!");
        }

        String message = config.getString("reward.success_message", "&a恭喜你成功兑换了礼包!");
        player.sendMessage(ChatColor.translateAlternateColorCodes('&', message));
    }

    private void sendClickableCode(CommandSender sender, String code) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.YELLOW + "兑换码: " + code);
            return;
        }

        Player player = (Player) sender;
        String prefix = getConfig().getString("code_prefix", "&e兑换码: &6");
        String fullMessage = ChatColor.translateAlternateColorCodes('&', prefix) + ChatColor.GOLD + code;

        TextComponent message = new TextComponent(fullMessage + ChatColor.GRAY + " [点击复制]");
        message.setClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, code));
        message.setHoverEvent(new HoverEvent(
                HoverEvent.Action.SHOW_TEXT,
                new ComponentBuilder(ChatColor.GRAY + "点击复制兑换码: " + ChatColor.GOLD + code).create()
        ));

        player.spigot().sendMessage(message);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("code")) {
            return false;
        }

        // /code reload
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.isOp() && !sender.hasPermission("codereward.reload")) {
                sender.sendMessage(ChatColor.RED + "你没有权限！");
                return true;
            }
            reloadConfig();
            loadCodes();
            vaultEnabled = getConfig().getBoolean("vault.enabled", false);
            if (vaultEnabled) {
                setupEconomy();
            }
            sender.sendMessage(ChatColor.GREEN + "配置已重载！当前可用兑换码: " + codes.size() + " 个");
            return true;
        }

        // /code list
        if (args.length == 1 && args[0].equalsIgnoreCase("list")) {
            if (!sender.isOp() && !sender.hasPermission("codereward.list")) {
                sender.sendMessage(ChatColor.RED + "你没有权限！");
                return true;
            }

            if (codes.isEmpty()) {
                sender.sendMessage(ChatColor.YELLOW + "当前没有可用的兑换码！");
                return true;
            }

            sender.sendMessage(ChatColor.GREEN + "=== 未使用的兑换码 (" + codes.size() + " 个) ===");
            for (String code : codes) {
                if (sender instanceof Player) {
                    sendClickableCode(sender, code);
                } else {
                    sender.sendMessage(ChatColor.YELLOW + code);
                }
            }
            return true;
        }

        // 玩家命令: /code <兑换码>
        if (args.length == 1 && sender instanceof Player) {
            Player player = (Player) sender;
            String code = args[0].trim();

            if (!code.matches("\\d{8}")) {
                player.sendMessage(ChatColor.RED + "兑换码格式错误！必须是8位数字！");
                return true;
            }

            if (!codes.contains(code)) {
                player.sendMessage(ChatColor.RED + "兑换码不存在或已失效！");
                return true;
            }

            codes.remove(code);
            saveCodes();
            giveReward(player);
            getLogger().info("玩家 " + player.getName() + " 使用了兑换码 " + code + "，剩余 " + codes.size() + " 个可用");
            return true;
        }

        // /code get [数量]
        if (args.length >= 1 && args[0].equalsIgnoreCase("get")) {
            if (!sender.isOp() && !sender.hasPermission("codereward.generate")) {
                sender.sendMessage(ChatColor.RED + "你没有权限！");
                return true;
            }

            int count = 1;
            if (args.length >= 2) {
                try {
                    count = Integer.parseInt(args[1]);
                    if (count <= 0 || count > 50) {
                        sender.sendMessage(ChatColor.RED + "数量必须是1-50之间！");
                        return true;
                    }
                } catch (NumberFormatException e) {
                    sender.sendMessage(ChatColor.RED + "请输入有效数字！");
                    return true;
                }
            }

            List<String> newCodes = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                String code = generateCode();
                codes.add(code);
                newCodes.add(code);
            }
            saveCodes();

            sender.sendMessage(ChatColor.GREEN + "生成 " + newCodes.size() + " 个兑换码，当前可用总数: " + codes.size());
            for (String code : newCodes) {
                sendClickableCode(sender, code);
            }
            return true;
        }

        sender.sendMessage(ChatColor.YELLOW + "=== CodeReward 插件 ===");
        sender.sendMessage(ChatColor.GRAY + "/code get [数量] - 生成兑换码 (OP)");
        sender.sendMessage(ChatColor.GRAY + "/code list - 查看未使用兑换码 (OP)");
        sender.sendMessage(ChatColor.GRAY + "/code reload - 重载配置 (OP)");
        sender.sendMessage(ChatColor.GRAY + "/code <8位数字> - 兑换礼包");
        return true;
    }

    // ========== Tab 补全（只有 OP 才能看到补全） ==========
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!command.getName().equalsIgnoreCase("code")) {
            return null;
        }

        // 非OP玩家不显示任何补全
        if (!sender.isOp() && !sender.hasPermission("codereward.admin")) {
            return null;
        }

        // /code [参数]
        if (args.length == 1) {
            List<String> suggestions = new ArrayList<>();
            String[] subCommands = {"get", "list", "reload"};
            String input = args[0].toLowerCase();

            for (String sub : subCommands) {
                if (sub.startsWith(input)) {
                    suggestions.add(sub);
                }
            }
            return suggestions.isEmpty() ? null : suggestions;
        }

        // /code get [数量]
        if (args.length == 2 && args[0].equalsIgnoreCase("get")) {
            List<String> suggestions = Arrays.asList("1", "5", "10", "20", "50");
            String input = args[1].toLowerCase();
            List<String> result = new ArrayList<>();
            for (String s : suggestions) {
                if (s.startsWith(input)) {
                    result.add(s);
                }
            }
            return result.isEmpty() ? null : result;
        }

        return null;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {}
}