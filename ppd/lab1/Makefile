CC ?= gcc
CFLAGS ?= -std=c11 -O3 -Wall -Wextra -pthread -Iinclude
TARGET = bin/bank_sim.exe

SRCS = src/main.c src/bank.c
OBJS = $(SRCS:.c=.o)

all: $(TARGET)

$(TARGET): $(OBJS)
	@if not exist bin mkdir bin
	$(CC) $(OBJS) -o $(TARGET) $(CFLAGS)

%.o: %.c
	$(CC) $(CFLAGS) -c $< -o $@

clean:
	rm -f $(OBJS) $(TARGET) 2>nul || (del /Q src\*.o bin\*.exe 2>nul)

.PHONY: all clean
