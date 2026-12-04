package com.typheye.wgpro.data;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;

import androidx.annotation.Nullable;

public final class DeviceDatabase extends SQLiteOpenHelper {
    public static final String DB = "devices.db";

    /** 模拟设备（模拟器）在 devices 表里的 type；与真机设备共用表但严格隔离查询。 */
    public static final String TYPE_VIRTUAL = "virtual";
    /**
     * 其他设备在 devices 表里的 type 标识。
     *
     * <p>设备页的「其他设备」标签只查询这一类；「穿戴设备」标签固定包含小米真机与模拟设备。
     * 非 Xiaomi 的已配对真机（历史上并入穿戴设备页）继续留在穿戴设备页，不迁入这一类。</p>
     */
    public static final String TYPE_OTHER = "other";
    /** 设备库 {@code class} 列里远程桌面设备的标识；其他设备共用 {@code type='other'}。 */
    public static final String CLASS_RDP = "rdp";
    private static final int VERSION = 3;

    public DeviceDatabase(Context c) {
        super(c, DB, null, VERSION);
    }

    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE devices(id TEXT PRIMARY KEY, model TEXT NOT NULL, type TEXT NOT NULL, "
                + "version TEXT, connected INTEGER, last_seen INTEGER, note TEXT, created_at INTEGER, "
                + "connected_at INTEGER, disconnected_at INTEGER, class TEXT)");
    }

    public void onUpgrade(SQLiteDatabase db, int o, int n) {
        if (o < 2) {
            db.execSQL("ALTER TABLE devices ADD COLUMN created_at INTEGER");
            db.execSQL("ALTER TABLE devices ADD COLUMN connected_at INTEGER");
            db.execSQL("ALTER TABLE devices ADD COLUMN disconnected_at INTEGER");
            db.execSQL("UPDATE devices SET created_at=last_seen WHERE created_at IS NULL");
            db.execSQL("UPDATE devices SET connected_at=last_seen WHERE connected<>0 AND connected_at IS NULL");
            db.execSQL("UPDATE devices SET disconnected_at=last_seen WHERE connected=0 AND disconnected_at IS NULL");
        }
        if (o < 3) {
            db.execSQL("ALTER TABLE devices ADD COLUMN class TEXT");
        }
    }

    @Override
    public void onOpen(SQLiteDatabase db) {
        super.onOpen(db);
        // 车机功能已移除：清理历史遗留的设备记录。放在 onOpen 而非升版本号，
        // 避免旧包覆盖新数据库时触发 "Can't downgrade database"。
        db.execSQL("DELETE FROM devices WHERE class='tcar' OR id LIKE 'tcar:%'");
        db.execSQL("UPDATE devices SET version='UnKnown Version' "
                + "WHERE version IS NULL OR TRIM(version)='' "
                + "OR version IN ('HyperOS 2.0','Unknow Version','Unknown Version')");
    }

    public boolean exists(String id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT 1 FROM devices WHERE id=?", new String[]{id});
        boolean x = c.moveToFirst();
        c.close();
        return x;
    }

    public void upsert(String id, String model, String type, boolean connected) {
        long now = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("id", id);
        v.put("model", model);
        v.put("type", type);
        v.put("version", "UnKnown Version");
        v.put("connected", connected ? 1 : 0);
        v.put("last_seen", now);
        v.put("created_at", now);
        if (connected) v.put("connected_at", now); else v.put("disconnected_at", now);
        getWritableDatabase().insertWithOnConflict("devices", null, v, SQLiteDatabase.CONFLICT_IGNORE);
    }

    /**
     * 带 {@code class} 的插入/更新（远程桌面用）。
     *
     * <p>与 {@link #upsert} 不同：同一个 id 已存在时更新显示名/类型/class/连接状态，
     * 不覆盖用户改过的备注与创建时间，方便编辑后刷新设备记录。</p>
     */
    public void upsertWithClass(String id, String model, String type, String cls, boolean connected) {
        long now = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("model", model);
        v.put("type", type);
        v.put("class", cls);
        v.put("connected", connected ? 1 : 0);
        v.put("last_seen", now);
        if (connected) v.put("connected_at", now); else v.put("disconnected_at", now);
        int updated = getWritableDatabase().update("devices", v, "id=?", new String[]{id});
        if (updated == 0) {
            v.put("id", id);
            v.put("version", "UnKnown Version");
            v.put("created_at", now);
            getWritableDatabase().insert("devices", null, v);
        }
    }

    public void remove(String id) {
        getWritableDatabase().delete("devices", "id=?", new String[]{id});
    }

    public void updateNote(String id, String note) {
        ContentValues v = new ContentValues();
        v.put("note", note);
        getWritableDatabase().update("devices", v, "id=?", new String[]{id});
    }

    /** 只更新 model 列（模拟设备的 model 列存的是**设备显示名**，修历史数据用）。 */
    public void updateModel(String id, String model) {
        ContentValues v = new ContentValues();
        v.put("model", model);
        getWritableDatabase().update("devices", v, "id=?", new String[]{id});
    }

    public int updateConnection(String id, boolean connected) {
        long now = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("connected", connected ? 1 : 0);
        v.put("last_seen", now);
        v.put(connected ? "connected_at" : "disconnected_at", now);
        return getWritableDatabase().update("devices", v, "id=? AND connected<>?",
                new String[]{id, connected ? "1" : "0"});
    }

    public int markConnectedDevicesOffline(String type) {
        long now = System.currentTimeMillis();
        ContentValues values = new ContentValues();
        values.put("connected", 0);
        values.put("last_seen", now);
        values.put("disconnected_at", now);
        return getWritableDatabase().update("devices", values,
                "type=? AND connected<>0", new String[]{type});
    }

    /** 进程重启后把某一类设备（例如 class='rdp'）的遗留连接状态清零。 */
    public int markClassConnectedOffline(String cls) {
        long now = System.currentTimeMillis();
        ContentValues values = new ContentValues();
        values.put("connected", 0);
        values.put("last_seen", now);
        values.put("disconnected_at", now);
        return getWritableDatabase().update("devices", values,
                "class=? AND connected<>0", new String[]{cls});
    }

    public int markOtherConnectedDevicesOffline(String type, String connectedId) {
        long now = System.currentTimeMillis();
        ContentValues values = new ContentValues();
        values.put("connected", 0);
        values.put("last_seen", now);
        values.put("disconnected_at", now);
        return getWritableDatabase().update("devices", values,
                "type=? AND id<>? AND connected<>0", new String[]{type, connectedId});
    }

    public Cursor get(String id) {
        return getReadableDatabase().rawQuery("SELECT * FROM devices WHERE id=?", new String[]{id});
    }

    public Cursor all(String type) {
        return getReadableDatabase().rawQuery("SELECT * FROM devices WHERE type=? ORDER BY last_seen DESC", new String[]{type});
    }

    /**
     * 全部设备行（**不分类型**）。
     *
     * <p>注意：不要用 {@code all(null)} 代替 —— SQL 里 {@code type=NULL} 恒为 NULL（不成立），
     * 会返回 0 行；调用方若据此判断"哪些实例还在用"，就会把所有运行目录都当孤儿删掉。</p>
     */
    public Cursor all() {
        return getReadableDatabase().rawQuery("SELECT * FROM devices ORDER BY last_seen DESC", null);
    }

    /** 取不属于给定任一类型的设备（按 last_seen 倒序）；空集合等价于 {@link #all()}。 */
    public Cursor allExceptAny(String... types) {
        if (types == null || types.length == 0) {
            return all();
        }
        StringBuilder where = new StringBuilder();
        for (int i = 0; i < types.length; i++) {
            if (i > 0) where.append(" AND ");
            where.append("type<>?");
        }
        return getReadableDatabase().rawQuery(
                "SELECT * FROM devices WHERE " + where + " ORDER BY last_seen DESC", types);
    }
}
