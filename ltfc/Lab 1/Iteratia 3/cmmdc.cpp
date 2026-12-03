#include <iostream>

using namespace std;

int main()
{
    int a;
    int b;
    int variabilalungarauraurau;
    cin >> a;
    cin >> b;
    while (a != b)
    {
        if (a > b)
        {
            a = a - b;
        }
        else
        {
            b = b - a;
        }
    }
    cout << "cmmdc = " << a << endl;
    return 0;
}
