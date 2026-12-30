# RewardedTodo Developer Guidelines

## Project Overview
RewardedTodo is an Android application that manages rewards and points using Todoist. It follows MVVM architecture with a multi-module structure to separate concerns.

## Project Structure
The project is organized into the following modules:

- **app**: Main application module
- **feature**: Feature modules (reward, auth, todo, setting)
- **domain**: Domain layer modules (reward, todo)
- **data**: Data layer modules (reward, auth, todo, ticket, todoist)
- **application**: Application layer modules (reward, todo)
- **common**: Common utilities (kvs, rewardserver, ui)
- **test**: Test modules

## Tech Stack
- **Language**: Kotlin
- **UI**: Jetpack Compose with Material Design
- **Architecture**: MVVM
- **Dependency Injection**: Dagger Hilt
- **Local Storage**: DataStore (Preferences)
- **Networking**: Retrofit with Moshi
- **Asynchronous Programming**: Coroutines
- **Navigation**: Jetpack Navigation Compose

## Building the Project
- Use Android Studio to open the project
- Build with Gradle: `./gradlew assembleDebug`
- Install on device: `./gradlew installDebug`

## Running Tests
- Run unit tests: `./gradlew testDebugUnitTest`
- Run specific module tests: `./gradlew :module:testDebugUnitTest`
- Run lint checks: `./gradlew lintDebug`

## Static Analysis
- Format Kotlin code: `./gradlew spotlessKotlinApply`
- Check code style: `./gradlew spotlessCheck`

## Development Workflow
1. Create a feature branch from main: `feature/your-feature-name`
2. Implement your changes following the architecture patterns
3. Write tests for your changes
4. Run tests and lint checks locally
5. Submit a pull request

## 機能実装時の参照ドキュメント

新しい機能を実装する際は、実装前に以下のドキュメントを読んでください：

- `docs/domain-model.md` - ドメインモデルとビジネスルール
- `docs/external-integration.md` - 外部システム（Todoist / Reward Server）との契約
- `docs/how-to-add-new-feature.md` - 機能追加の手順（レイヤー順・DI登録まで）
- `docs/module-dependency.md` - モジュール依存関係と禁止ルール
- `docs/di-setup.md` - Hilt DI構成とファイル配置

## Best Practices
- Follow the existing architecture pattern (MVVM)
- Keep modules focused on their specific responsibilities
- Write unit tests for new functionality
- Use Compose previews for UI components
- Follow Kotlin coding conventions
- Use dependency injection with Hilt
- Keep feature modules independent and reusable

