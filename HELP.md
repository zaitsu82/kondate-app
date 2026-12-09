# Getting Started

### Reference Documentation
詳細な情報については、以下のセクションをご覧ください：
* [公式な Apache Maven ドキュメンテーション](https://maven.apache.org/guides/index.html)
* [Spring Boot Maven Plugin Reference Guide](https://docs.spring.io/spring-boot/4.2.0/maven-plugin)
* [OCI イメージの作成](https://docs.spring.io/spring-boot/4.2.0/maven-plugin/build-image.html)
* [SpringDoc OpenAPI](https://springdoc.org/)
* [Spring Web](https://docs.spring.io/spring-boot/4.2.0/reference/web/servlet.html)
* [Spring Data JPA](https://docs.spring.io/spring-boot/4.2.0/reference/data/sql.html#data.sql.jpa-and-spring-data)
* [Validation](https://docs.spring.io/spring-boot/4.2.0/reference/io/validation.html)
* [Spring Security](https://docs.spring.io/spring-boot/4.2.0/reference/web/spring-security.html)

### Guides
以下のガイドは、具体的な機能の使用方法を示します：
* [SpringDoc OpenAPI](https://github.com/springdoc/springdoc-openapi-demos/)
* [RESTful Web Service のビルド](https://spring.io/guides/gs/rest-service/)
* [Spring MVC でウェブコンテンツを提供する](https://spring.io/guides/gs/serving-web-content/)
* [Spring で REST サービスを構築する](https://spring.io/guides/tutorials/rest/)
* [JPA でデータへのアクセス](https://spring.io/guides/gs/accessing-data-jpa/)
* [フォーム入力の検証](https://spring.io/guides/gs/validating-form-input/)
* [Web アプリケーションのセキュリティ](https://spring.io/guides/gs/securing-web/)
* [Spring Boot と OAuth2](https://spring.io/guides/tutorials/spring-boot-oauth2/)
* [LDAP でユーザーを認証する](https://spring.io/guides/gs/authenticating-ldap/)

### Maven Parent overrides

Maven の設計により、親 POM からプロジェクト POM へ要素が継承されます。
ほとんどの継承は問題ありませんが、親から継承される不要な要素（`<license>` と `<developers>`）も継承されます。
これを防ぐために、プロジェクト POM にはこれらの要素の空のオーバーライドが含まれています。
手動で別の親に切り替えて実際に継承したい場合は、これらのオーバーライドを削除する必要があります。

