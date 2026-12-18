package db.migration;

import com.areumz.devqueue.exception.InvalidUrlException;
import com.areumz.devqueue.url.UrlNormalizer;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

// 이 마이그레이션은 만든 시점의 규칙으로 계산한다. 규칙을 바꾸면 새 마이그레이션을 추가한다
public class V7__BackfillArticleUrlKey extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        // 커넥션은 Flyway 소유라 닫지 않는다
        Connection connection = context.getConnection();
        try (Statement select = connection.createStatement();
                ResultSet rows = select.executeQuery("SELECT id, url FROM article WHERE url_key IS NULL");
                PreparedStatement update = connection.prepareStatement(
                        "UPDATE article SET url_key = ? WHERE id = ?")) {
            while (rows.next()) {
                long id = rows.getLong("id");
                update.setString(1, key(id, rows.getString("url")));
                update.setLong(2, id);
                update.executeUpdate();
            }
        }
    }

    private static String key(long id, String url) {
        try {
            return UrlNormalizer.normalize(url);
        } catch (InvalidUrlException e) {
            // 주소는 로그에 남기지 않는다
            throw new IllegalStateException("url_key를 만들 수 없는 article id=" + id, e);
        }
    }
}
