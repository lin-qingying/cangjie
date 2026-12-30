@Attribute[TEST_GENERATED] protected class DriverTest <: TestClass {
    @Attribute[TestCase_0]
    public func mariadbTest(): Unit {
        let driver = DriverManager.getDriver("mariadb").getOrThrow()
        let username =("username", "test_user")
        let password =("password", "test_user")
        let database =("database", "driver_test")
        let sslMode =("ssl.mode", "disabled")
        let dataSource = driver.open("mariadb://localhost:3306",[username, password, database, sslMode])
        let connection = dataSource.connect()
        insetTest(connection)
        queryTest(connection)
    }
    
    @Attribute[TestCase_1]
    public func mysqlTest(): Unit {
        let driver = DriverManager.getDriver("mariadb").getOrThrow()
        let username =("username", "test_user")
        let password =("password", "test_user")
        let database =("database", "driver_test")
        let sslMode =("ssl.mode", "disabled")
        let dataSource = driver.open("mariadb://localhost:3306",[username, password, database, sslMode])
        let connection = dataSource.connect()
        insetTest(connection)
        queryTest(connection)
    }
    
    @Attribute[TestCase_2]
    public func tidbTest(): Unit {
        let driver = DriverManager.getDriver("mariadb").getOrThrow()
        let username =("username", "root")
        let password =("password", "")
        let database =("database", "driver_test")
        let sslMode =("ssl.mode", "disabled")
        let dataSource = driver.open("mariadb://localhost:3306",[username, password, database, sslMode])
        let connection = dataSource.connect()
        insetTest(connection)
    }
    
    @Attribute[TestCase_3]
    public func ocaseBaseTest(): Unit {
        let driver = DriverManager.getDriver("mariadb").getOrThrow()
        let username =("username", "root")
        let password =("password", "")
        let database =("database", "driver_test")
        let sslMode =("ssl.mode", "disabled")
        let dataSource = driver.open("mariadb://localhost:3306",[username, password, database, sslMode])
        let connection = dataSource.connect()
        insetTest(connection)
    }
    
    @Attribute[TestCase_4]
    public func pooledDatasourceTest(): Unit {
        let driver = DriverManager.getDriver("mariadb").getOrThrow()
        let username =("username", "test_user")
        let password =("password", "test_user")
        let database =("database", "driver_test")
        let sslMode =("ssl.mode", "disabled")
        let timeout =("pool.connection.timeout", "10")
        let idleTimeout =("pool.idle.timeout", "1")
        let keepaliveTime =("pool.keepalive.time", "0.5")
        let maxIdleSize =("pool.max.idle.size", "30")
        let maxLifeTime =("pool.max.life.time", "10")
        let maxSize =("pool.max.size", "100")
        let params = ArrayList <(String, String) >()
        params.add(username)
        params.add(password)
        params.add(database)
        params.add(sslMode)
        params.add(timeout)
        params.add(idleTimeout)
        params.add(keepaliveTime)
        params.add(maxIdleSize)
        params.add(maxLifeTime)
        params.add(maxSize)
        let dataSource = driver.open("mariadb://localhost:3306", params.toArray())
        let pool =(dataSource as PooledDatasource)??throw Exception()
        pool.idleTimeout |> println
        pool.maxSize |> println
        pool.maxIdleSize |> println
        pool.maxLifeTime |> println
        pool.connectionTimeout |> println
        pool.keepaliveTime |> println
        let conn = dataSource.connect()
        conn.close()
        dataSource.connect()
    }
    
    init() {
    }
    private func classConfiguration(): Configuration {
        let configuration = Configuration()
        
        return configuration
    }
    public override func asTestSuite(): TestSuite {
        
        let suiteConfiguration = classConfiguration()
        let suiteBuilder = TestSuite.builder("DriverTest").configure(suiteConfiguration)
        
        { => let caseConfig = Configuration()
            
            let mariadbTestTestFunc = { => mariadbTest();() }
            suiteBuilder.add(
            UnitTestCase.create(
            "mariadbTest",
            configuration: caseConfig,
            body: mariadbTestTestFunc
            )
            )
            
        }()
        
        
        { => let caseConfig = Configuration()
            
            let mysqlTestTestFunc = { => mysqlTest();() }
            suiteBuilder.add(
            UnitTestCase.create(
            "mysqlTest",
            configuration: caseConfig,
            body: mysqlTestTestFunc
            )
            )
            
        }()
        
        
        { => let caseConfig = Configuration()
            
            let tidbTestTestFunc = { => tidbTest();() }
            suiteBuilder.add(
            UnitTestCase.create(
            "tidbTest",
            configuration: caseConfig,
            body: tidbTestTestFunc
            )
            )
            
        }()
        
        
        { => let caseConfig = Configuration()
            
            let ocaseBaseTestTestFunc = { => ocaseBaseTest();() }
            suiteBuilder.add(
            UnitTestCase.create(
            "ocaseBaseTest",
            configuration: caseConfig,
            body: ocaseBaseTestTestFunc
            )
            )
            
        }()
        
        
        { => let caseConfig = Configuration()
            
            let pooledDatasourceTestTestFunc = { => pooledDatasourceTest();() }
            suiteBuilder.add(
            UnitTestCase.create(
            "pooledDatasourceTest",
            configuration: caseConfig,
            body: pooledDatasourceTestTestFunc
            )
            )
            
        }()
        
        return suiteBuilder.build()
    }
    private func inheritedFromClassAnnotatedByTestTemplate < T >(): TestSuite where T <: TestClass {
        throw Exception("Unreachable code")
    }
}


interface TestPackageExtension_DriverTest {
    func registerDriverTest(): Unit
}
extend TestPackage <: TestPackageExtension_DriverTest {
    @Attribute[TEST_REGISTER]
    public func registerDriverTest() {
        registerSuite({ => DriverTest().asTestSuite() })
    }
}
