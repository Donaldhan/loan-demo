
# 测试脚本
* 计息和还款，当前脚本还不支持，需要手动触发

[](/app/src/main/resources/test-case.md)
[](/app/src/main/resources/test-case.sh)



# 连接h2 db
```shell
java -cp ~/.m2/repository/com/h2database/h2/2.2.224/h2-2.2.224.jar \
org.h2.tools.Shell \
-url "jdbc:h2:file:/System/Volumes/Data/resource/github/loan-demo/data/loandb;MODE=MySQL;DATABASE_TO_LOWER=TRUE;AUTO_SERVER=TRUE" \
-user sa -password ""
```
* dbeaver 连接h2时，必须命令行连接，产生data/loandb.lock.db文件，在使用dbeaver连接；



